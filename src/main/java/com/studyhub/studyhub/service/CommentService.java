package com.studyhub.studyhub.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.Comment;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.CommentRepository;

@Service
public class CommentService {

    public record CommentThread(Comment comment, List<CommentThread> replies) {
        public int totalReplyCount() {
            int count = 0;
            for (CommentThread child : replies) {
                count += 1 + child.totalReplyCount();
            }
            return count;
        }
    }

    private final CommentRepository commentRepository;
    private final AnnouncementService announcementService;

    public CommentService(CommentRepository commentRepository,
                          AnnouncementService announcementService) {
        this.commentRepository = commentRepository;
        this.announcementService = announcementService;
    }

    public List<Comment> findByAnnouncement(Announcement announcement) {
        return commentRepository.findByAnnouncementOrderByCreatedAtAsc(announcement);
    }

    public Map<Long, List<Comment>> findGroupedByAnnouncements(List<Announcement> announcements) {
        Map<Long, List<Comment>> grouped = new LinkedHashMap<>();
        if (announcements == null || announcements.isEmpty()) {
            return grouped;
        }
        for (Announcement a : announcements) {
            grouped.put(a.getId(), new ArrayList<>());
        }
        for (Comment c : commentRepository.findByAnnouncementInOrderByCreatedAtAsc(announcements)) {
            grouped.computeIfAbsent(c.getAnnouncement().getId(), id -> new ArrayList<>()).add(c);
        }
        return grouped;
    }

    public Map<Long, List<CommentThread>> findThreadsByAnnouncements(List<Announcement> announcements) {
        Map<Long, List<CommentThread>> result = new LinkedHashMap<>();
        if (announcements == null || announcements.isEmpty()) {
            return result;
        }
        for (Announcement a : announcements) {
            result.put(a.getId(), new ArrayList<>());
        }

        List<Comment> all = commentRepository.findByAnnouncementInOrderByCreatedAtAsc(announcements);
        Map<Long, CommentThread> nodeById = new LinkedHashMap<>();
        for (Comment c : all) {
            nodeById.put(c.getId(), new CommentThread(c, new ArrayList<>()));
        }

        for (Comment c : all) {
            CommentThread node = nodeById.get(c.getId());
            Comment parent = c.getParentComment();
            if (parent != null && nodeById.containsKey(parent.getId())) {
                nodeById.get(parent.getId()).replies().add(node);
            } else {
                result.computeIfAbsent(c.getAnnouncement().getId(), id -> new ArrayList<>()).add(node);
            }
        }
        return result;
    }

    public Comment add(Long announcementId, String text, User author) {
        return add(announcementId, text, author, null);
    }

    public java.util.Set<Long> findAncestorIds(Long commentId) {
        java.util.Set<Long> ids = new java.util.HashSet<>();
        if (commentId == null) return ids;
        Comment current = commentRepository.findById(commentId).orElse(null);
        while (current != null) {
            ids.add(current.getId());
            current = current.getParentComment();
        }
        return ids;
    }

    @Transactional
    public Comment add(Long announcementId, String text, User author, Long parentCommentId) {
        Announcement announcement = announcementService.findById(announcementId);
        Comment c = new Comment();
        c.setAnnouncement(announcement);
        c.setAuthor(author);
        c.setText(text.trim());

        if (parentCommentId != null) {
            Comment parent = commentRepository.findById(parentCommentId)
                    .orElseThrow(() -> new IllegalArgumentException("Parent comment not found: " + parentCommentId));
            if (!parent.getAnnouncement().getId().equals(announcementId)) {
                throw new IllegalArgumentException("Reply does not belong to this announcement.");
            }
            c.setParentComment(parent);
        }

        return commentRepository.save(c);
    }

    @Transactional
    public void delete(Long commentId, User currentUser) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("Comment not found: " + commentId));

        boolean isTeacher = currentUser.getRole() == Role.TEACHER;
        boolean isAuthor = comment.getAuthor() != null
                && comment.getAuthor().getId().equals(currentUser.getId());
        if (!isTeacher && !isAuthor) {
            throw new AccessDeniedException("You can only delete your own comments.");
        }

        // Delete replies bottom-up so self-referencing FK constraints never fail
        List<Comment> allInAnnouncement = commentRepository.findByAnnouncementOrderByCreatedAtAsc(comment.getAnnouncement());
        List<Comment> toDeleteBottomUp = new ArrayList<>();
        collectSubtreeBottomUp(comment, allInAnnouncement, toDeleteBottomUp);
        for (Comment target : toDeleteBottomUp) {
            target.setParentComment(null);
        }
        commentRepository.deleteAll(toDeleteBottomUp);
    }

    private void collectSubtreeBottomUp(Comment root, List<Comment> all, List<Comment> out) {
        for (Comment candidate : all) {
            if (candidate.getParentComment() != null
                    && candidate.getParentComment().getId().equals(root.getId())) {
                collectSubtreeBottomUp(candidate, all, out);
            }
        }
        out.add(root);
    }
}
