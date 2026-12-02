package com.studyhub.studyhub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.User;

public interface StudyClassRepository extends JpaRepository<StudyClass, Long> {
    List<StudyClass> findByTeacherOrderByCreatedAtDesc(User teacher);
    Optional<StudyClass> findByJoinCodeIgnoreCase(String joinCode);
    boolean existsByJoinCodeIgnoreCase(String joinCode);
    long countByTeacher(User teacher);
}
