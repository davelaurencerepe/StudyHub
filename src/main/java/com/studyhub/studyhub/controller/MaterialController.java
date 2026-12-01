package com.studyhub.studyhub.controller;

import com.studyhub.studyhub.model.Material;
import com.studyhub.studyhub.service.FileStorageService;
import com.studyhub.studyhub.service.MaterialService;
import com.studyhub.studyhub.service.UserService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.security.Principal;

@Controller
@RequestMapping("/materials")
public class MaterialController {

    private final MaterialService materialService;
    private final FileStorageService fileStorageService;
    private final UserService userService;

    public MaterialController(MaterialService materialService,
                              FileStorageService fileStorageService,
                              UserService userService) {
        this.materialService = materialService;
        this.fileStorageService = fileStorageService;
        this.userService = userService;
    }

    // ---------- Materials Vault ----------
    @GetMapping
    public String list(Model model) {
        model.addAttribute("materials", materialService.findAll());
        return "materials-list";
    }

    // ---------- teacher: upload ----------
    @GetMapping("/upload")
    public String uploadForm() {
        return "materials-upload";
    }

    @PostMapping("/upload")
    public String upload(@RequestParam String title,
                         @RequestParam("file") MultipartFile file,
                         Principal principal,
                         Model model,
                         RedirectAttributes redirect) {

        if (title.isBlank()) {
            model.addAttribute("error", "Please enter a title.");
            return "materials-upload";
        }

        try {
            materialService.upload(title, file, userService.getByEmail(principal.getName()));
        } catch (IllegalArgumentException e) {      // wrong type or no file chosen
            model.addAttribute("error", e.getMessage());
            model.addAttribute("title", title);
            return "materials-upload";
        }

        redirect.addFlashAttribute("message", "File uploaded.");
        return "redirect:/materials";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String tooLarge(RedirectAttributes redirect) {
        redirect.addFlashAttribute("error", "File is too large (limit is 10 MB).");
        return "redirect:/materials/upload";
    }

    // ---------- everyone: download ----------
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        Material m;
        Resource resource;
        try {
            m = materialService.findById(id);
            resource = fileStorageService.load(m.getStoredFileName());   // looked up by id, never by user input
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }

        String type = m.getContentType() != null ? m.getContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(m.getOriginalFileName(), StandardCharsets.UTF_8)
                                .build().toString())
                .body(resource);
    }

    // ---------- teacher: delete ----------
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        materialService.delete(id);
        redirect.addFlashAttribute("message", "File deleted.");
        return "redirect:/materials";
    }
}