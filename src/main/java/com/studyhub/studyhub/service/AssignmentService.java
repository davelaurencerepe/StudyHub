package com.studyhub.studyhub.service;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.AssignmentRepository;
import com.studyhub.studyhub.repository.TaskStatusRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AssignmentService {

    /** One row in the student's checklist: an assignment plus this student's status. */
    public static class AssignmentView {
        private final Assignment assignment;
        private final boolean done;
        private final long daysLeft;

        public AssignmentView(Assignment assignment, boolean done, long daysLeft) {
            this.assignment = assignment;
            this.done = done;
            this.daysLeft = daysLeft;
        }

        public Assignment getAssignment() { return assignment; }
        public boolean isDone() { return done; }
        public long getDaysLeft() { return daysLeft; }
        public boolean isOverdue() { return !done && daysLeft < 0; }
    }

    private final AssignmentRepository assignmentRepository;
    private final TaskStatusRepository taskStatusRepository;

    public AssignmentService(AssignmentRepository assignmentRepository,
                             TaskStatusRepository taskStatusRepository) {
        this.assignmentRepository = assignmentRepository;
        this.taskStatusRepository = taskStatusRepository;
    }

    public List<Assignment> findAll() {
        return assignmentRepository.findAllByOrderByDueDateAsc();
    }

    public Assignment findById(Long id) {
        return assignmentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Assignment not found: " + id));
    }

    public Assignment save(Assignment assignment, User creator) {
        if (assignment.getId() == null) {
            assignment.setCreatedBy(creator);
        }
        return assignmentRepository.save(assignment);
    }

    @Transactional
    public void delete(Long id) {
        Assignment a = findById(id);
        taskStatusRepository.deleteByAssignment(a);   // task rows reference the assignment
        assignmentRepository.delete(a);
    }

    /**
     * Checklist for one student. filter = "all", "done" or "pending".
     * A missing TaskStatus row simply means Pending.
     */
    public List<AssignmentView> findAllWithStatus(User student, String filter) {
        Map<Long, Boolean> doneByAssignment = new HashMap<>();
        for (TaskStatus ts : taskStatusRepository.findByStudent(student)) {
            doneByAssignment.put(ts.getAssignment().getId(), ts.isDone());
        }

        LocalDate today = LocalDate.now();
        return findAll().stream()
                .map(a -> new AssignmentView(
                        a,
                        doneByAssignment.getOrDefault(a.getId(), false),
                        ChronoUnit.DAYS.between(today, a.getDueDate())))
                .filter(v -> switch (filter == null ? "all" : filter) {
                    case "done" -> v.isDone();
                    case "pending" -> !v.isDone();
                    default -> true;
                })
                .toList();
    }

    public List<AssignmentView> findUpcoming(User student, int count) {
        return findAllWithStatus(student, "pending").stream()
                .filter(v -> v.getDaysLeft() >= 0)
                .limit(count)
                .toList();
    }

    /** Pending assignments (including overdue ones first) for the student dashboard. */
    public List<AssignmentView> findPendingForDashboard(User student, int count) {
        return findAllWithStatus(student, "pending").stream()
                .limit(count)
                .toList();
    }

    public long countOverdue(User student) {
        return findAllWithStatus(student, "pending").stream()
                .filter(AssignmentView::isOverdue)
                .count();
    }
}