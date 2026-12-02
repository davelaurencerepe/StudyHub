package com.studyhub.studyhub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.QuizSubmission;
import com.studyhub.studyhub.model.User;

public interface QuizSubmissionRepository extends JpaRepository<QuizSubmission, Long> {
    Optional<QuizSubmission> findByAssignmentAndStudent(Assignment assignment, User student);
    List<QuizSubmission> findByAssignmentOrderBySubmittedAtDesc(Assignment assignment);
    List<QuizSubmission> findByAssignmentIn(List<Assignment> assignments);
    void deleteByAssignment(Assignment assignment);
    void deleteByAssignmentIn(List<Assignment> assignments);
}
