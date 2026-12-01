package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.Announcement;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
    List<Announcement> findAllByOrderByPostedAtDesc();

    List<Announcement> findByTitleContainingIgnoreCaseOrContentContainingIgnoreCaseOrderByPostedAtDesc(
            String title, String content);
}