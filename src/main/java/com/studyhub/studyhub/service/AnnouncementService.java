package com.studyhub.studyhub.service;

import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.AnnouncementRepository;
import com.studyhub.studyhub.repository.CommentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;
    private final CommentRepository commentRepository;

    public AnnouncementService(AnnouncementRepository announcementRepository,
                               CommentRepository commentRepository) {
        this.announcementRepository = announcementRepository;
        this.commentRepository = commentRepository;
    }

    public List<Announcement> findAll() {
        return announcementRepository.findAllByOrderByPostedAtDesc();
    }

    public List<Announcement> findLatest(int count) {
        List<Announcement> all = findAll();
        return all.size() <= count ? all : all.subList(0, count);
    }

    public long count() {
        return announcementRepository.count();
    }

    public List<Announcement> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return findAll();
        }
        String k = keyword.trim();
        return announcementRepository
                .findByTitleContainingIgnoreCaseOrContentContainingIgnoreCaseOrderByPostedAtDesc(k, k);
    }

    public Announcement findById(Long id) {
        return announcementRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Announcement not found: " + id));
    }

    public Announcement save(Announcement announcement, User author) {
        if (announcement.getId() == null) {
            announcement.setAuthor(author);   // new post: set author; postedAt is automatic
        }
        return announcementRepository.save(announcement);
    }

    @Transactional
    public void delete(Long id) {
        Announcement a = findById(id);
        commentRepository.deleteByAnnouncement(a);   // comments reference the announcement
        announcementRepository.delete(a);
    }
}