package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.QuizIntegrityEvent;
import com.studyhub.studyhub.model.User;

public interface QuizIntegrityEventRepository extends JpaRepository<QuizIntegrityEvent, Long> {
    List<QuizIntegrityEvent> findByAssignmentOrderByOccurredAtDesc(Assignment assignment);
    List<QuizIntegrityEvent> findByAssignmentAndStudentOrderByOccurredAtAsc(Assignment assignment, User student);
    void deleteByAssignment(Assignment assignment);
    void deleteByAssignmentIn(List<Assignment> assignments);
}
