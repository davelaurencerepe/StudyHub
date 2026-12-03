package com.studyhub.studyhub.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "assignment_id"}))
public class TaskStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private User student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    private boolean done = false;

    private LocalDateTime submittedAt;

    @Column(name = "quiz_started_at")
    private LocalDateTime quizStartedAt;

    private String originalFileName;
    private String storedFileName;
    private String contentType;
    private Long fileSize;

    @Column(name = "submission_link", length = 1000)
    private String submissionLink;

    @Column(name = "submission_link_text", length = 255)
    private String submissionLinkText;

    @Column(length = 500)
    private String submissionNote;

    public TaskStatus() {}

    public TaskStatus(User student, Assignment assignment, boolean done) {
        this.student = student;
        this.assignment = assignment;
        this.done = done;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getStudent() { return student; }
    public void setStudent(User student) { this.student = student; }
    public Assignment getAssignment() { return assignment; }
    public void setAssignment(Assignment assignment) { this.assignment = assignment; }
    public boolean isDone() { return done; }
    public void setDone(boolean done) { this.done = done; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getQuizStartedAt() { return quizStartedAt; }
    public void setQuizStartedAt(LocalDateTime quizStartedAt) { this.quizStartedAt = quizStartedAt; }
    public String getOriginalFileName() { return originalFileName; }
    public void setOriginalFileName(String originalFileName) { this.originalFileName = originalFileName; }
    public String getStoredFileName() { return storedFileName; }
    public void setStoredFileName(String storedFileName) { this.storedFileName = storedFileName; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public String getSubmissionLink() { return submissionLink; }
    public void setSubmissionLink(String submissionLink) { this.submissionLink = submissionLink; }
    public String getSubmissionLinkText() { return submissionLinkText; }
    public void setSubmissionLinkText(String submissionLinkText) { this.submissionLinkText = submissionLinkText; }
    public String getSubmissionNote() { return submissionNote; }
    public void setSubmissionNote(String submissionNote) { this.submissionNote = submissionNote; }

    public boolean hasFile() {
        return storedFileName != null && !storedFileName.isBlank();
    }

    public boolean hasLink() {
        return submissionLink != null && !submissionLink.isBlank();
    }

    public boolean hasCustomLinkText() {
        return submissionLinkText != null && !submissionLinkText.isBlank();
    }

    public String getDisplayLinkText() {
        return hasCustomLinkText() ? submissionLinkText : submissionLink;
    }

    public String getFormattedSize() {
        if (fileSize == null || fileSize < 0) return "—";
        if (fileSize < 1024) return fileSize + " B";
        if (fileSize < 1024 * 1024) return String.format("%.1f KB", fileSize / 1024.0);
        return String.format("%.2f MB", fileSize / (1024.0 * 1024.0));
    }
}