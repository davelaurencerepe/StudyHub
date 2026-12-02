package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.QuizAnswer;
import com.studyhub.studyhub.model.QuizSubmission;

public interface QuizAnswerRepository extends JpaRepository<QuizAnswer, Long> {
    List<QuizAnswer> findBySubmissionOrderByIdAsc(QuizSubmission submission);
    void deleteBySubmissionIn(List<QuizSubmission> submissions);
    void deleteByQuestionAssignment(Assignment assignment);
}
