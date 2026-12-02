package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.studyhub.studyhub.model.Material;
import com.studyhub.studyhub.model.StudyClass;

public interface MaterialRepository extends JpaRepository<Material, Long> {
    List<Material> findAllByOrderByUploadedAtDesc();

    List<Material> findByTitleContainingIgnoreCaseOrOriginalFileNameContainingIgnoreCaseOrderByUploadedAtDesc(
            String title, String originalFileName);

    List<Material> findByStudyClassInOrderByUploadedAtDesc(List<StudyClass> classes);

    @Query("SELECT m FROM Material m WHERE m.studyClass IN :classes "
         + "AND (LOWER(m.title) LIKE LOWER(CONCAT('%', :kw, '%')) "
         + "OR LOWER(COALESCE(m.originalFileName, '')) LIKE LOWER(CONCAT('%', :kw, '%'))) "
         + "ORDER BY m.uploadedAt DESC")
    List<Material> searchByClasses(@Param("classes") List<StudyClass> classes, @Param("kw") String kw);

    long countByStudyClassIn(List<StudyClass> classes);
}