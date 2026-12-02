package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.Comment;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByAnnouncementOrderByCreatedAtAsc(Announcement announcement);
    List<Comment> findByAnnouncementInOrderByCreatedAtAsc(List<Announcement> announcements);
    void deleteByAnnouncement(Announcement announcement);   // used when a teacher deletes an announcement
    void deleteByAnnouncementIn(List<Announcement> announcements);
}