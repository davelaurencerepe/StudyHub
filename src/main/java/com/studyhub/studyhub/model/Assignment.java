package com.studyhub.studyhub.model;

import java.time.LocalDate;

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

@Entity
public class Assignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "assignment_type", length = 20)
    private AssignmentType type = AssignmentType.TASK;

    @Column(name = "time_limit_minutes")
    private Integer timeLimitMinutes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id")
    private StudyClass studyClass;

    public Assignment() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public AssignmentType getType() { return type == null ? AssignmentType.TASK : type; }
    public void setType(AssignmentType type) { this.type = type == null ? AssignmentType.TASK : type; }
    public boolean isQuiz() { return getType() == AssignmentType.QUIZ; }
    public Integer getTimeLimitMinutes() { return timeLimitMinutes; }
    public void setTimeLimitMinutes(Integer timeLimitMinutes) { this.timeLimitMinutes = timeLimitMinutes; }
    public boolean hasTimeLimit() { return timeLimitMinutes != null && timeLimitMinutes > 0; }

    public Integer getTimeLimitHoursPart() {
        return hasTimeLimit() ? timeLimitMinutes / 60 : null;
    }

    public Integer getTimeLimitMinutesPart() {
        return hasTimeLimit() ? timeLimitMinutes % 60 : null;
    }

    public String getFormattedTimeLimit() {
        if (!hasTimeLimit()) {
            return "";
        }
        int hrs = timeLimitMinutes / 60;
        int mins = timeLimitMinutes % 60;
        if (hrs > 0 && mins > 0) {
            return hrs + (hrs == 1 ? " hr " : " hrs ") + mins + " min";
        }
        if (hrs > 0) {
            return hrs + (hrs == 1 ? " hr" : " hrs");
        }
        return mins + " min";
    }

    /** Resolves separate hours (0-24) and minutes (0-59) inputs into total minutes (1-1440), or null if both are blank. */
    public static Integer resolveTimeLimitMinutes(Integer hours, Integer minutes) {
        if (hours == null && minutes == null) {
            return null;
        }
        int h = hours != null ? hours : 0;
        int m = minutes != null ? minutes : 0;
        if (h < 0 || h > 24) {
            throw new IllegalArgumentException("Hours must be between 0 and 24.");
        }
        if (m < 0 || m > 59) {
            throw new IllegalArgumentException("Minutes must be between 0 and 59.");
        }
        int total = (h * 60) + m;
        if (total < 1) {
            throw new IllegalArgumentException("Time limit must be at least 1 minute, or leave blank for no limit.");
        }
        if (total > 1440) {
            throw new IllegalArgumentException("Time limit cannot exceed 24 hours.");
        }
        return total;
    }
    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public StudyClass getStudyClass() { return studyClass; }
    public void setStudyClass(StudyClass studyClass) { this.studyClass = studyClass; }
}