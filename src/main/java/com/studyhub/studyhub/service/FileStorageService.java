package com.studyhub.studyhub.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "doc", "docx");
    private static final Set<String> SUBMISSION_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "txt", "zip", "png", "jpg", "jpeg");

    private final Path root;

    public FileStorageService(@Value("${studyhub.upload-dir:uploads}") String uploadDir) throws IOException {
        this.root = Paths.get(uploadDir.trim()).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    /** Saves a study material file under a random name and returns that stored name. */
    public String store(MultipartFile file) {
        return storeWithAllowedExtensions(file, ALLOWED_EXTENSIONS,
                "Only PDF, DOC and DOCX files are allowed.");
    }

    /** Saves a student assignment submission file under a random name. */
    public String storeSubmission(MultipartFile file) {
        return storeWithAllowedExtensions(file, SUBMISSION_EXTENSIONS,
                "Allowed formats: PDF, DOC, DOCX, TXT, ZIP, PNG, JPG.");
    }

    private String storeWithAllowedExtensions(MultipartFile file, Set<String> allowed, String errorMsg) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please choose a file to upload.");
        }

        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase(Locale.ROOT) : "";

        if (!allowed.contains(ext)) {
            throw new IllegalArgumentException(errorMsg);
        }

        validateFileSignature(file, ext);

        String storedName = UUID.randomUUID() + "." + ext;
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, root.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Could not save the file.", e);
        }
        return storedName;
    }

    private void validateFileSignature(MultipartFile file, String ext) {
        if ("txt".equals(ext)) {
            return;
        }
        byte[] header = new byte[4];
        try (InputStream in = file.getInputStream()) {
            int read = in.readNBytes(header, 0, header.length);
            if (read < 3 || !matchesMagicBytes(ext, header, read)) {
                throw new IllegalArgumentException(
                        "File contents do not match the selected ." + ext.toUpperCase(Locale.ROOT) + " format.");
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the uploaded file.", e);
        }
    }

    private boolean matchesMagicBytes(String ext, byte[] h, int read) {
        return switch (ext) {
            case "pdf" -> read >= 4 && h[0] == 0x25 && h[1] == 0x50 && h[2] == 0x44 && h[3] == 0x46;
            case "doc" -> read >= 4 && (h[0] & 0xFF) == 0xD0 && (h[1] & 0xFF) == 0xCF
                    && (h[2] & 0xFF) == 0x11 && (h[3] & 0xFF) == 0xE0;
            case "docx", "zip" -> read >= 4 && h[0] == 0x50 && h[1] == 0x4B && h[2] == 0x03 && h[3] == 0x04;
            case "png" -> read >= 4 && (h[0] & 0xFF) == 0x89 && h[1] == 0x50 && h[2] == 0x4E && h[3] == 0x47;
            case "jpg", "jpeg" -> read >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8
                    && (h[2] & 0xFF) == 0xFF;
            default -> false;
        };
    }

    public Resource load(String storedName) {
        Path path = root.resolve(storedName).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid file name.");
        }
        try {
            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists()) {
                throw new IllegalArgumentException("File not found.");
            }
            return resource;
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Invalid file name.", e);
        }
    }

    public void delete(String storedName) {
        try {
            Path path = root.resolve(storedName).normalize();
            if (path.startsWith(root)) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
            // file already gone or locked; the database row is still removed
        }
    }
}