package com.studyhub.studyhub.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.studyhub.studyhub.model.Material;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.MaterialRepository;

@Service
public class MaterialService {

    private final MaterialRepository materialRepository;
    private final FileStorageService fileStorageService;

    public MaterialService(MaterialRepository materialRepository,
                           FileStorageService fileStorageService) {
        this.materialRepository = materialRepository;
        this.fileStorageService = fileStorageService;
    }

    public List<Material> findAll() {
        return materialRepository.findAllByOrderByUploadedAtDesc();
    }

    public List<Material> findByClasses(List<StudyClass> classes) {
        if (classes == null || classes.isEmpty()) {
            return List.of();
        }
        return materialRepository.findByStudyClassInOrderByUploadedAtDesc(classes);
    }

    public List<Material> findLatestForClasses(List<StudyClass> classes, int count) {
        List<Material> all = findByClasses(classes);
        return all.size() <= count ? all : all.subList(0, count);
    }

    public List<Material> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return findAll();
        }
        String k = keyword.trim();
        return materialRepository
                .findByTitleContainingIgnoreCaseOrOriginalFileNameContainingIgnoreCaseOrderByUploadedAtDesc(k, k);
    }

    public List<Material> searchForClasses(List<StudyClass> classes, String keyword) {
        if (classes == null || classes.isEmpty()) {
            return List.of();
        }
        if (keyword == null || keyword.isBlank()) {
            return materialRepository.findByStudyClassInOrderByUploadedAtDesc(classes);
        }
        return materialRepository.searchByClasses(classes, keyword.trim());
    }

    public List<Material> findLatest(int count) {
        List<Material> all = findAll();
        return all.size() <= count ? all : all.subList(0, count);
    }

    public long count() {
        return materialRepository.count();
    }

    public long countByClasses(List<StudyClass> classes) {
        if (classes == null || classes.isEmpty()) {
            return 0;
        }
        return materialRepository.countByStudyClassIn(classes);
    }

    public Material findById(Long id) {
        return materialRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Material not found: " + id));
    }

    public Material upload(String title, MultipartFile file, User uploader, StudyClass studyClass) {
        String storedName = fileStorageService.store(file);

        Material m = new Material();
        m.setTitle(title.trim());
        m.setOriginalFileName(file.getOriginalFilename());
        m.setStoredFileName(storedName);
        m.setContentType(file.getContentType());
        m.setFileSize(file.getSize());
        m.setUploadedBy(uploader);
        m.setStudyClass(studyClass);
        return materialRepository.save(m);
    }

    public Material upload(String title, MultipartFile file, User uploader) {
        return upload(title, file, uploader, null);
    }

    public void delete(Long id) {
        Material m = findById(id);
        fileStorageService.delete(m.getStoredFileName());
        materialRepository.delete(m);
    }
}