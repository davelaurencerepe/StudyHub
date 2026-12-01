package com.studyhub.studyhub.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.AssignmentRepository;
import com.studyhub.studyhub.repository.TaskStatusRepository;

@Service
public class TaskStatusService {

    private final TaskStatusRepository taskStatusRepository;
    private final AssignmentRepository assignmentRepository;

    public TaskStatusService(TaskStatusRepository taskStatusRepository,
                             AssignmentRepository assignmentRepository) {
        this.taskStatusRepository = taskStatusRepository;
        this.assignmentRepository = assignmentRepository;
    }

    /** Flip Done/Pending. Creates the row the first time a student ticks a task. */
    @Transactional
    public void toggle(User student, Long assignmentId) {
        Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new IllegalArgumentException("Assignment not found: " + assignmentId));

        TaskStatus status = taskStatusRepository
                .findByStudentAndAssignment(student, assignment)
                .orElseGet(() -> new TaskStatus(student, assignment, false));

        status.setDone(!status.isDone());
        taskStatusRepository.save(status);
    }

    public long countDone(User student) {
        return taskStatusRepository.countByStudentAndDoneTrue(student);
    }

    public long countDoneForAssignment(Assignment assignment) {
        return taskStatusRepository.countByAssignmentAndDoneTrue(assignment);
    }

    public long countTotal() {
        return assignmentRepository.count();
    }

    public int progressPercent(User student) {
        long total = countTotal();
        return total == 0 ? 0 : (int) (countDone(student) * 100 / total);
    }
}