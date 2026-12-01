package com.studyhub.studyhub.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.Comment;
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

    public Comment add(Long announcementId, String text, User author) {
        Comment c = new Comment();
        c.setAnnouncement(announcementService.findById(announcementId));
        c.setAuthor(author);
        c.setText(text.trim());
        return commentRepository.save(c);
    }
}