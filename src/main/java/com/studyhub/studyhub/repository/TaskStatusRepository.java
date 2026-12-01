package com.studyhub.studyhub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;

public interface TaskStatusRepository extends JpaRepository<TaskStatus, Long> {
    Optional<TaskStatus> findByStudentAndAssignment(User student, Assignment assignment);
    List<TaskStatus> findByStudent(User student);
    long countByStudentAndDoneTrue(User student);
    long countByAssignmentAndDoneTrue(Assignment assignment);
    void deleteByAssignment(Assignment assignment);   // used when a teacher deletes an assignment
}