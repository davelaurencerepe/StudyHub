package com.studyhub.studyhub.model;

import java.time.LocalDateTime;

import com.studyhub.studyhub.util.TimeFormatUtil;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class Announcement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 2000)
    private String content;

    private LocalDateTime postedAt = LocalDateTime.now();

    private Boolean pinned = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    private User author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id")
    private StudyClass studyClass;

    public Announcement() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(LocalDateTime postedAt) { this.postedAt = postedAt; }
    public boolean isPinned() { return Boolean.TRUE.equals(pinned); }
    public void setPinned(boolean pinned) { this.pinned = pinned; }
    public User getAuthor() { return author; }
    public void setAuthor(User author) { this.author = author; }
    public StudyClass getStudyClass() { return studyClass; }
    public void setStudyClass(StudyClass studyClass) { this.studyClass = studyClass; }

    public String getFormattedPostedAt() {
        return TimeFormatUtil.formatRelative(postedAt);
    }

    public String getExactPostedAt() {
        return TimeFormatUtil.formatExact(postedAt);
    }
}