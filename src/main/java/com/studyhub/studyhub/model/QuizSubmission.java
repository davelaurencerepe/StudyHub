package com.studyhub.studyhub.model;

import java.time.LocalDateTime;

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
@Table(
    name = "quiz_submission",
    uniqueConstraints = @UniqueConstraint(columnNames = {"assignment_id", "student_id"})
)
public class QuizSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private User student;

    private int score;
    private int maxScore;
    private LocalDateTime startedAt;
    private LocalDateTime submittedAt = LocalDateTime.now();

    private int tabSwitchCount;
    private int windowBlurCount;
    private int copyPasteCount;
    private int fullscreenExitCount;

    public QuizSubmission() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Assignment getAssignment() { return assignment; }
    public void setAssignment(Assignment assignment) { this.assignment = assignment; }
    public User getStudent() { return student; }
    public void setStudent(User student) { this.student = student; }
    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }
    public int getMaxScore() { return maxScore; }
    public void setMaxScore(int maxScore) { this.maxScore = maxScore; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public int getTabSwitchCount() { return tabSwitchCount; }
    public void setTabSwitchCount(int tabSwitchCount) { this.tabSwitchCount = tabSwitchCount; }
    public int getWindowBlurCount() { return windowBlurCount; }
    public void setWindowBlurCount(int windowBlurCount) { this.windowBlurCount = windowBlurCount; }
    public int getCopyPasteCount() { return copyPasteCount; }
    public void setCopyPasteCount(int copyPasteCount) { this.copyPasteCount = copyPasteCount; }
    public int getFullscreenExitCount() { return fullscreenExitCount; }
    public void setFullscreenExitCount(int fullscreenExitCount) { this.fullscreenExitCount = fullscreenExitCount; }

    public int getTotalFlags() {
        return tabSwitchCount + windowBlurCount + copyPasteCount + fullscreenExitCount;
    }

    public int getPercentScore() {
        return maxScore <= 0 ? 0 : (int) Math.round(score * 100.0 / maxScore);
    }
}
