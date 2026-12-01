package com.studyhub.studyhub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.Material;

public interface MaterialRepository extends JpaRepository<Material, Long> {
    List<Material> findAllByOrderByUploadedAtDesc();
}