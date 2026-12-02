package com.studyhub.studyhub.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "quiz_integrity_event")
public class QuizIntegrityEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private User student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private IntegrityEventType eventType;

    @Column(length = 500)
    private String detail;

    private LocalDateTime occurredAt = LocalDateTime.now();

    public QuizIntegrityEvent() {}

    public QuizIntegrityEvent(Assignment assignment, User student, IntegrityEventType eventType, String detail) {
        this.assignment = assignment;
        this.student = student;
        this.eventType = eventType;
        this.detail = detail;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Assignment getAssignment() { return assignment; }
    public void setAssignment(Assignment assignment) { this.assignment = assignment; }
    public User getStudent() { return student; }
    public void setStudent(User student) { this.student = student; }
    public IntegrityEventType getEventType() { return eventType; }
    public void setEventType(IntegrityEventType eventType) { this.eventType = eventType; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime occurredAt) { this.occurredAt = occurredAt; }

    public String getHumanLabel() {
        return switch (eventType) {
            case TAB_SWITCH -> "Opened new tab / hid quiz";
            case WINDOW_COVERED -> "Window covered / focus lost";
            case FULLSCREEN_EXIT -> "Exited fullscreen mode";
            case COPY_ATTEMPT -> "Attempted to copy text";
            case PASTE_ATTEMPT -> "Attempted to paste text";
            case CUT_ATTEMPT -> "Attempted to cut text";
        };
    }
}
