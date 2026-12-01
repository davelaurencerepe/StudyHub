package com.studyhub.studyhub.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.studyhub.studyhub.model.Material;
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

    public List<Material> findLatest(int count) {
        List<Material> all = findAll();
        return all.size() <= count ? all : all.subList(0, count);
    }

    public long count() {
        return materialRepository.count();
    }

    public Material findById(Long id) {
        return materialRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Material not found: " + id));
    }

    public Material upload(String title, MultipartFile file, User uploader) {
        String storedName = fileStorageService.store(file);

        Material m = new Material();
        m.setTitle(title.trim());
        m.setOriginalFileName(file.getOriginalFilename());
        m.setStoredFileName(storedName);
        m.setContentType(file.getContentType());
        m.setUploadedBy(uploader);
        return materialRepository.save(m);
    }

    public void delete(Long id) {
        Material m = findById(id);
        fileStorageService.delete(m.getStoredFileName());
        materialRepository.delete(m);
    }
}