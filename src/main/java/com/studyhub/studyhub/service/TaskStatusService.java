package com.studyhub.studyhub.service;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.AssignmentType;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.AssignmentRepository;
import com.studyhub.studyhub.repository.TaskStatusRepository;

@Service
public class TaskStatusService {

    private final TaskStatusRepository taskStatusRepository;
    private final AssignmentRepository assignmentRepository;
    private final FileStorageService fileStorageService;

    public TaskStatusService(TaskStatusRepository taskStatusRepository,
                             AssignmentRepository assignmentRepository,
                             FileStorageService fileStorageService) {
        this.taskStatusRepository = taskStatusRepository;
        this.assignmentRepository = assignmentRepository;
        this.fileStorageService = fileStorageService;
    }

    /** Student submits a required file and/or link to mark a TASK assignment as submitted. */
    @Transactional
    public TaskStatus submitFile(User student, Assignment assignment, MultipartFile file, String note) {
        return submitFile(student, assignment, file, null, null, note);
    }

    /** Student submits a file, an external link, or both for a TASK assignment. */
    @Transactional
    public TaskStatus submitFile(User student,
                                 Assignment assignment,
                                 MultipartFile file,
                                 String link,
                                 String note) {
        return submitFile(student, assignment, file, link, null, note);
    }

    /** Student submits a file and/or link with optional link display text for a TASK assignment. */
    @Transactional
    public TaskStatus submitFile(User student,
                                 Assignment assignment,
                                 MultipartFile file,
                                 String link,
                                 String linkText,
                                 String note) {
        if (assignment.getType() != AssignmentType.TASK) {
            throw new IllegalArgumentException("Quizzes must be completed through the quiz form.");
        }
        if (assignment.isClosed()) {
            throw new IllegalArgumentException("Submissions are closed for this assignment.");
        }

        boolean hasNewFile = file != null && !file.isEmpty();
        String normalizedLink = normalizeAndValidateLink(link);
        String normalizedLinkText = (normalizedLink == null || linkText == null || linkText.isBlank())
                ? null
                : linkText.trim();
        if (normalizedLinkText != null && normalizedLinkText.length() > 255) {
            throw new IllegalArgumentException("Link description must be 255 characters or fewer.");
        }

        TaskStatus status = taskStatusRepository
                .findByStudentAndAssignment(student, assignment)
                .orElseGet(() -> new TaskStatus(student, assignment, false));

        if (!hasNewFile && normalizedLink == null && !status.hasFile()) {
            throw new IllegalArgumentException("Please choose a file to upload or attach a link.");
        }

        if (hasNewFile) {
            String storedName = fileStorageService.storeSubmission(file);
            if (status.hasFile()) {
                fileStorageService.delete(status.getStoredFileName());
            }
            status.setOriginalFileName(file.getOriginalFilename());
            status.setStoredFileName(storedName);
            status.setContentType(file.getContentType());
            status.setFileSize(file.getSize());
        }

        status.setDone(true);
        status.setSubmittedAt(LocalDateTime.now());
        status.setSubmissionLink(normalizedLink);
        status.setSubmissionLinkText(normalizedLinkText);
        status.setSubmissionNote(note == null || note.isBlank() ? null : note.trim());
        return taskStatusRepository.save(status);
    }

    /** Student undoes submission and removes their uploaded file and/or link. */
    @Transactional
    public void unsubmit(User student, Assignment assignment) {
        if (assignment.getType() != AssignmentType.TASK) {
            throw new IllegalArgumentException("Submitted quizzes cannot be unsubmitted.");
        }
        if (assignment.isClosed()) {
            throw new IllegalArgumentException("Submissions are closed for this assignment.");
        }
        TaskStatus status = taskStatusRepository
                .findByStudentAndAssignment(student, assignment)
                .orElseThrow(() -> new IllegalArgumentException("No submission found to undo."));

        if (status.hasFile()) {
            fileStorageService.delete(status.getStoredFileName());
        }
        status.setDone(false);
        status.setSubmittedAt(null);
        status.setOriginalFileName(null);
        status.setStoredFileName(null);
        status.setContentType(null);
        status.setFileSize(null);
        status.setSubmissionLink(null);
        status.setSubmissionLinkText(null);
        status.setSubmissionNote(null);
        taskStatusRepository.save(status);
    }

    private String normalizeAndValidateLink(String rawLink) {
        if (rawLink == null || rawLink.isBlank()) {
            return null;
        }
        String candidate = rawLink.trim();
        if (!candidate.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")) {
            candidate = "https://" + candidate;
        }
        if (candidate.length() > 1000) {
            throw new IllegalArgumentException("Link must be 1000 characters or fewer.");
        }
        try {
            URI uri = URI.create(candidate);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                throw new IllegalArgumentException("Link must start with http:// or https://.");
            }
            String host = uri.getHost();
            if (host == null || host.isBlank() || (!host.contains(".") && !"localhost".equalsIgnoreCase(host))) {
                throw new IllegalArgumentException("Please enter a valid link URL (e.g. https://drive.google.com/...).");
            }
            return uri.toString();
        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && (e.getMessage().startsWith("Link must")
                    || e.getMessage().startsWith("Please enter a valid link"))) {
                throw e;
            }
            throw new IllegalArgumentException("Please enter a valid link URL (e.g. https://drive.google.com/...).");
        }
    }

    @Transactional
    public void markQuizDone(User student, Assignment assignment) {
        TaskStatus status = taskStatusRepository
                .findByStudentAndAssignment(student, assignment)
                .orElseGet(() -> new TaskStatus(student, assignment, false));
        status.setDone(true);
        status.setSubmittedAt(LocalDateTime.now());
        taskStatusRepository.save(status);
    }

    @Transactional
    public LocalDateTime startOrGetQuizStart(User student, Assignment assignment) {
        TaskStatus status = taskStatusRepository
                .findByStudentAndAssignment(student, assignment)
                .orElseGet(() -> new TaskStatus(student, assignment, false));
        if (status.getQuizStartedAt() == null) {
            status.setQuizStartedAt(LocalDateTime.now());
            taskStatusRepository.save(status);
        }
        return status.getQuizStartedAt();
    }

    public Optional<LocalDateTime> getQuizStartedAt(User student, Assignment assignment) {
        return taskStatusRepository.findByStudentAndAssignment(student, assignment)
                .map(TaskStatus::getQuizStartedAt);
    }

    public Optional<TaskStatus> findByStudentAndAssignment(User student, Assignment assignment) {
        return taskStatusRepository.findByStudentAndAssignment(student, assignment);
    }

    public TaskStatus findById(Long id) {
        return taskStatusRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Submission not found: " + id));
    }

    public long countDone(User student) {
        return taskStatusRepository.countByStudentAndDoneTrue(student);
    }

    public long countDoneForAssignment(Assignment assignment) {
        return taskStatusRepository.countByAssignmentAndDoneTrue(assignment);
    }

    public Map<Long, Long> countDoneByAssignments(List<Assignment> assignments) {
        Map<Long, Long> counts = new HashMap<>();
        if (assignments == null || assignments.isEmpty()) {
            return counts;
        }
        for (Object[] row : taskStatusRepository.countDoneByAssignmentIn(assignments)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    public List<TaskStatus> findByAssignment(Assignment assignment) {
        return taskStatusRepository.findByAssignment(assignment);
    }

    public long countTotal() {
        return assignmentRepository.count();
    }
}
