package com.studyhub.studyhub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;

public interface TaskStatusRepository extends JpaRepository<TaskStatus, Long> {
    Optional<TaskStatus> findByStudentAndAssignment(User student, Assignment assignment);
    List<TaskStatus> findByStudent(User student);
    List<TaskStatus> findByAssignment(Assignment assignment);
    List<TaskStatus> findByAssignmentIn(List<Assignment> assignments);
    long countByStudentAndDoneTrue(User student);
    long countByAssignmentAndDoneTrue(Assignment assignment);

    @Query("SELECT ts.assignment.id, COUNT(ts) FROM TaskStatus ts "
         + "WHERE ts.done = true AND ts.assignment IN :assignments GROUP BY ts.assignment.id")
    List<Object[]> countDoneByAssignmentIn(@Param("assignments") List<Assignment> assignments);

    void deleteByAssignment(Assignment assignment);   // used when a teacher deletes an assignment
    void deleteByAssignmentIn(List<Assignment> assignments);
    void deleteByStudentAndAssignmentIn(User student, List<Assignment> assignments);
}