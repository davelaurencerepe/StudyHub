package com.studyhub.studyhub.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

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

    @Column(name = "due_time")
    private LocalTime dueTime;

    @Column(name = "close_at")
    private LocalDateTime closeAt;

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
    public LocalTime getDueTime() { return dueTime; }
    public void setDueTime(LocalTime dueTime) { this.dueTime = dueTime; }
    public boolean hasDueTime() { return dueTime != null; }
    public LocalDateTime getCloseAt() { return closeAt; }
    public void setCloseAt(LocalDateTime closeAt) { this.closeAt = closeAt; }
    public boolean hasCloseAt() { return closeAt != null; }
    public LocalDate getCloseDate() { return closeAt != null ? closeAt.toLocalDate() : null; }
    public LocalTime getCloseTime() { return closeAt != null ? closeAt.toLocalTime() : null; }

    public LocalDateTime getEffectiveDueDateTime() {
        if (dueDate == null) {
            return null;
        }
        return dueTime != null ? LocalDateTime.of(dueDate, dueTime) : LocalDateTime.of(dueDate, LocalTime.MAX);
    }

    public boolean isPastDue() {
        LocalDateTime effectiveDue = getEffectiveDueDateTime();
        return effectiveDue != null && LocalDateTime.now().isAfter(effectiveDue);
    }

    public boolean isClosed() {
        return closeAt != null && !LocalDateTime.now().isBefore(closeAt);
    }

    public String getFormattedDueTime() {
        if (dueTime == null) {
            return "";
        }
        return dueTime.format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
    }

    public String getFormattedDueDeadline() {
        if (dueDate == null) {
            return "";
        }
        String datePart = dueDate.format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH));
        return dueTime != null ? datePart + " at " + getFormattedDueTime() : datePart;
    }

    public String getFormattedCloseAt() {
        if (closeAt == null) {
            return "";
        }
        return closeAt.format(DateTimeFormatter.ofPattern("MMMM d, yyyy 'at' h:mm a", Locale.ENGLISH));
    }

    /** Resolves optional closing date/time inputs relative to the assignment due date/time, or null if both are blank. */
    public static LocalDateTime resolveCloseAt(LocalDate dueDate,
                                             LocalTime dueTime,
                                             LocalDate closeDate,
                                             LocalTime closeTime) {
        if (closeDate == null && closeTime == null) {
            return null;
        }
        if (dueDate == null) {
            throw new IllegalArgumentException("Please choose a due date before setting a closing time.");
        }
        if (closeDate != null && closeDate.isBefore(dueDate)) {
            throw new IllegalArgumentException("Closing date cannot be earlier than the due date.");
        }
        LocalDate effectiveDate = closeDate != null ? closeDate : dueDate;
        LocalTime effectiveTime = closeTime != null ? closeTime : LocalTime.of(23, 59);
        LocalDateTime resolved = LocalDateTime.of(effectiveDate, effectiveTime);
        if (dueTime != null && resolved.isBefore(LocalDateTime.of(dueDate, dueTime))) {
            throw new IllegalArgumentException("Closing date and time cannot be earlier than the due deadline.");
        }
        return resolved;
    }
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