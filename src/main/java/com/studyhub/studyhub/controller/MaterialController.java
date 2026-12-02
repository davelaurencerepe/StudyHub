package com.studyhub.studyhub.controller;

import com.studyhub.studyhub.model.Material;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.FileStorageService;
import com.studyhub.studyhub.service.MaterialService;
import com.studyhub.studyhub.service.StudyClassService;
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
import java.util.List;

@Controller
@RequestMapping("/materials")
public class MaterialController {

    private final MaterialService materialService;
    private final FileStorageService fileStorageService;
    private final UserService userService;
    private final StudyClassService studyClassService;

    public MaterialController(MaterialService materialService,
                              FileStorageService fileStorageService,
                              UserService userService,
                              StudyClassService studyClassService) {
        this.materialService = materialService;
        this.fileStorageService = fileStorageService;
        this.userService = userService;
        this.studyClassService = studyClassService;
    }

    // ---------- Materials Vault ----------
    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Long classId,
                       Principal principal,
                       Model model) {
        User user = userService.getByEmail(principal.getName());
        List<StudyClass> allUserClasses = studyClassService.findClassesForUser(user);
        List<StudyClass> allowedClasses = studyClassService.resolveAllowedClasses(user, classId);

        model.addAttribute("materials", materialService.searchForClasses(allowedClasses, keyword));
        model.addAttribute("classes", allUserClasses);
        model.addAttribute("selectedClassId", classId);
        model.addAttribute("keyword", keyword);
        return "materials-list";
    }

    // ---------- teacher: upload ----------
    @GetMapping("/upload")
    public String uploadForm(@RequestParam(required = false) Long classId,
                             Principal principal,
                             Model model) {
        User teacher = userService.getByEmail(principal.getName());
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);
        if (classes.isEmpty()) {
            return "redirect:/classes?needClass=1";
        }
        model.addAttribute("classes", classes);
        model.addAttribute("selectedClassId", classId);
        return "materials-upload";
    }

    @PostMapping("/upload")
    public String upload(@RequestParam(required = false) Long classId,
                         @RequestParam String title,
                         @RequestParam("file") MultipartFile file,
                         Principal principal,
                         Model model,
                         RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);
        if (classes.isEmpty()) {
            return "redirect:/classes?needClass=1";
        }

        if (classId == null) {
            model.addAttribute("error", "Please select a class.");
            model.addAttribute("classes", classes);
            model.addAttribute("title", title);
            return "materials-upload";
        }
        if (title.isBlank()) {
            model.addAttribute("error", "Please enter a title.");
            model.addAttribute("classes", classes);
            model.addAttribute("selectedClassId", classId);
            return "materials-upload";
        }
        if (title.trim().length() > 255) {
            model.addAttribute("error", "Title must be 255 characters or fewer.");
            model.addAttribute("classes", classes);
            model.addAttribute("selectedClassId", classId);
            model.addAttribute("title", title);
            return "materials-upload";
        }

        StudyClass sc = studyClassService.findOwnedByTeacher(classId, teacher);
        try {
            materialService.upload(title, file, teacher, sc);
        } catch (IllegalArgumentException e) {      // wrong type or no file chosen
            model.addAttribute("error", e.getMessage());
            model.addAttribute("classes", classes);
            model.addAttribute("selectedClassId", classId);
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

    // ---------- everyone: download & inline PDF preview ----------
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id, Principal principal) {
        return serveFile(id, false, principal);
    }

    @GetMapping("/{id}/view")
    public ResponseEntity<Resource> view(@PathVariable Long id, Principal principal) {
        return serveFile(id, true, principal);
    }

    private ResponseEntity<Resource> serveFile(Long id, boolean inlineRequested, Principal principal) {
        User user = userService.getByEmail(principal.getName());
        Material m;
        Resource resource;
        try {
            m = materialService.findById(id);
            studyClassService.verifyAccess(m.getStudyClass(), user);
            resource = fileStorageService.load(m.getStoredFileName());   // looked up by id, never by user input
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }

        String type = m.getContentType() != null ? m.getContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE;
        boolean inline = inlineRequested && m.isPdf();
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(m.getOriginalFileName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(resource);
    }

    // ---------- teacher: delete ----------
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        Material m = materialService.findById(id);
        studyClassService.verifyAccess(m.getStudyClass(), teacher);
        materialService.delete(id);
        redirect.addFlashAttribute("message", "File deleted.");
        return "redirect:/materials";
    }
}