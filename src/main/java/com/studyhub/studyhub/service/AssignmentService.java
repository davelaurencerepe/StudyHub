package com.studyhub.studyhub.service;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.AssignmentRepository;
import com.studyhub.studyhub.repository.TaskStatusRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        public boolean isOverdue() { return !done && assignment.isPastDue(); }
        public boolean isClosed() { return assignment.isClosed(); }
    }

    public record StudentProgressRow(User student, boolean done, TaskStatus taskStatus) {}

    private final AssignmentRepository assignmentRepository;
    private final TaskStatusRepository taskStatusRepository;
    private final FileStorageService fileStorageService;
    private final QuizService quizService;

    public AssignmentService(AssignmentRepository assignmentRepository,
                             TaskStatusRepository taskStatusRepository,
                             FileStorageService fileStorageService,
                             QuizService quizService) {
        this.assignmentRepository = assignmentRepository;
        this.taskStatusRepository = taskStatusRepository;
        this.fileStorageService = fileStorageService;
        this.quizService = quizService;
    }

    public List<Assignment> findAll() {
        return assignmentRepository.findAllByOrderByDueDateAsc();
    }

    public List<Assignment> findByClasses(List<StudyClass> classes) {
        if (classes == null || classes.isEmpty()) {
            return List.of();
        }
        return assignmentRepository.findByStudyClassInOrderByDueDateAsc(classes);
    }

    public List<Assignment> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return findAll();
        }
        String k = keyword.trim();
        return assignmentRepository
                .findByTitleContainingIgnoreCaseOrDescriptionContainingIgnoreCaseOrderByDueDateAsc(k, k);
    }

    public List<Assignment> searchForClasses(List<StudyClass> classes, String keyword) {
        if (classes == null || classes.isEmpty()) {
            return List.of();
        }
        if (keyword == null || keyword.isBlank()) {
            return assignmentRepository.findByStudyClassInOrderByDueDateAsc(classes);
        }
        return assignmentRepository.searchByClasses(classes, keyword.trim());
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
        for (TaskStatus ts : taskStatusRepository.findByAssignment(a)) {
            if (ts.hasFile()) {
                fileStorageService.delete(ts.getStoredFileName());
            }
        }
        quizService.deleteQuizData(a);
        taskStatusRepository.deleteByAssignment(a);   // task rows reference the assignment
        assignmentRepository.delete(a);
    }

    /**
     * Checklist or teacher list with status/date filter and optional keyword search.
     * Student filters: "all", "done", "pending".
     * Teacher filters: "all", "upcoming", "overdue".
     */
    public List<AssignmentView> findFiltered(User user, String filter, String keyword) {
        return toAssignmentViews(user, search(keyword), filter);
    }

    public List<AssignmentView> findFilteredForClasses(User user, List<StudyClass> classes, String filter, String keyword) {
        return toAssignmentViews(user, searchForClasses(classes, keyword), filter);
    }

    private List<AssignmentView> toAssignmentViews(User user, List<Assignment> assignments, String filter) {
        if (assignments.isEmpty()) {
            return List.of();
        }
        Map<Long, Boolean> doneByAssignment = new HashMap<>();
        boolean isTeacher = user.getRole() == Role.TEACHER;
        if (!isTeacher) {
            for (TaskStatus ts : taskStatusRepository.findByStudent(user)) {
                doneByAssignment.put(ts.getAssignment().getId(), ts.isDone());
            }
        }

        LocalDate today = LocalDate.now();
        String activeFilter = filter == null ? "all" : filter;

        return assignments.stream()
                .map(a -> new AssignmentView(
                        a,
                        !isTeacher && doneByAssignment.getOrDefault(a.getId(), false),
                        ChronoUnit.DAYS.between(today, a.getDueDate())))
                .filter(v -> {
                    if (isTeacher) {
                        return switch (activeFilter) {
                            case "upcoming" -> !v.getAssignment().isPastDue();
                            case "overdue" -> v.getAssignment().isPastDue();
                            default -> true;
                        };
                    }
                    return switch (activeFilter) {
                        case "done" -> v.isDone();
                        case "pending" -> !v.isDone();
                        case "overdue" -> v.isOverdue();
                        default -> true;
                    };
                })
                .toList();
    }

    /**
     * Checklist for one student. filter = "all", "done" or "pending".
     * A missing TaskStatus row simply means Pending.
     */
    public List<AssignmentView> findAllWithStatus(User student, String filter) {
        return findFiltered(student, filter, null);
    }

    public List<AssignmentView> findUpcoming(User student, int count) {
        return findAllWithStatus(student, "pending").stream()
                .filter(v -> !v.getAssignment().isPastDue())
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

    public List<StudentProgressRow> getStudentProgress(Assignment assignment, List<User> students) {
        Map<Long, TaskStatus> statusByStudent = new HashMap<>();
        for (TaskStatus ts : taskStatusRepository.findByAssignment(assignment)) {
            statusByStudent.put(ts.getStudent().getId(), ts);
        }
        return students.stream()
                .sorted(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER))
                .map(s -> {
                    TaskStatus ts = statusByStudent.get(s.getId());
                    return new StudentProgressRow(s, ts != null && ts.isDone(), ts);
                })
                .toList();
    }
}