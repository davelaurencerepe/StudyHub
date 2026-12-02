package com.studyhub.studyhub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.studyhub.studyhub.model.ClassEnrollment;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.User;

public interface ClassEnrollmentRepository extends JpaRepository<ClassEnrollment, Long> {
    List<ClassEnrollment> findByStudentOrderByJoinedAtDesc(User student);
    List<ClassEnrollment> findByStudyClassOrderByJoinedAtDesc(StudyClass studyClass);
    List<ClassEnrollment> findByStudyClassIn(List<StudyClass> classes);
    boolean existsByStudyClassAndStudent(StudyClass studyClass, User student);
    Optional<ClassEnrollment> findByStudyClassAndStudent(StudyClass studyClass, User student);
    long countByStudyClass(StudyClass studyClass);
    void deleteByStudyClass(StudyClass studyClass);

    @Query("SELECT ce.studyClass.id, COUNT(ce) FROM ClassEnrollment ce WHERE ce.studyClass IN :classes GROUP BY ce.studyClass.id")
    List<Object[]> countStudentsByClassIn(@Param("classes") List<StudyClass> classes);
}
