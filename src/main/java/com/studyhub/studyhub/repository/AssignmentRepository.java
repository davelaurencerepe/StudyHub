package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.StudyClass;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    List<Assignment> findAllByOrderByDueDateAsc();

    List<Assignment> findByTitleContainingIgnoreCaseOrDescriptionContainingIgnoreCaseOrderByDueDateAsc(
            String title, String description);

    List<Assignment> findByStudyClassInOrderByDueDateAsc(List<StudyClass> classes);

    @Query("SELECT a FROM Assignment a WHERE a.studyClass IN :classes "
         + "AND (LOWER(a.title) LIKE LOWER(CONCAT('%', :kw, '%')) "
         + "OR LOWER(COALESCE(a.description, '')) LIKE LOWER(CONCAT('%', :kw, '%'))) "
         + "ORDER BY a.dueDate ASC")
    List<Assignment> searchByClasses(@Param("classes") List<StudyClass> classes, @Param("kw") String kw);
}