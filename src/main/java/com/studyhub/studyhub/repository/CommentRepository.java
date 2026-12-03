package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.Comment;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByAnnouncementOrderByCreatedAtAsc(Announcement announcement);
    List<Comment> findByAnnouncementInOrderByCreatedAtAsc(List<Announcement> announcements);

    @Modifying
    @Query("UPDATE Comment c SET c.parentComment = null WHERE c.announcement = :announcement")
    void clearParentLinksByAnnouncement(@Param("announcement") Announcement announcement);

    @Modifying
    @Query("UPDATE Comment c SET c.parentComment = null WHERE c.announcement IN :announcements")
    void clearParentLinksByAnnouncementIn(@Param("announcements") List<Announcement> announcements);

    void deleteByAnnouncement(Announcement announcement);   // used when a teacher deletes an announcement
    void deleteByAnnouncementIn(List<Announcement> announcements);
}
