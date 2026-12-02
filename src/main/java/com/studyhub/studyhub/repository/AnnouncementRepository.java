package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.StudyClass;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
    List<Announcement> findAllByOrderByPinnedDescPostedAtDesc();

    List<Announcement> findByTitleContainingIgnoreCaseOrContentContainingIgnoreCaseOrderByPinnedDescPostedAtDesc(
            String title, String content);

    List<Announcement> findByStudyClassInOrderByPinnedDescPostedAtDesc(List<StudyClass> classes);

    @Query("SELECT a FROM Announcement a WHERE a.studyClass IN :classes "
         + "AND (LOWER(a.title) LIKE LOWER(CONCAT('%', :kw, '%')) "
         + "OR LOWER(a.content) LIKE LOWER(CONCAT('%', :kw, '%'))) "
         + "ORDER BY a.pinned DESC, a.postedAt DESC")
    List<Announcement> searchByClasses(@Param("classes") List<StudyClass> classes, @Param("kw") String kw);

    long countByStudyClassIn(List<StudyClass> classes);
}