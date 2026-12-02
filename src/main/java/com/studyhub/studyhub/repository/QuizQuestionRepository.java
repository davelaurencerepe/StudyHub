package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.QuizQuestion;

public interface QuizQuestionRepository extends JpaRepository<QuizQuestion, Long> {
    List<QuizQuestion> findByAssignmentOrderByQuestionOrderAsc(Assignment assignment);
    void deleteByAssignment(Assignment assignment);
    void deleteByAssignmentIn(List<Assignment> assignments);
}
