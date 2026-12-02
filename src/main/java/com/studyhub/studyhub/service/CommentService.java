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

    public Comment add(Long announcementId, String text, User author) {
        Comment c = new Comment();
        c.setAnnouncement(announcementService.findById(announcementId));
        c.setAuthor(author);
        c.setText(text.trim());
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
        commentRepository.delete(comment);
    }
}