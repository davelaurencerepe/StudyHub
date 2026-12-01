package com.studyhub.studyhub.controller;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.Comment;
import com.studyhub.studyhub.service.AnnouncementService;
import com.studyhub.studyhub.service.CommentService;
import com.studyhub.studyhub.service.UserService;

@Controller
@RequestMapping("/announcements")
public class AnnouncementController {

    private final AnnouncementService announcementService;
    private final CommentService commentService;
    private final UserService userService;

    public AnnouncementController(AnnouncementService announcementService,
                                  CommentService commentService,
                                  UserService userService) {
        this.announcementService = announcementService;
        this.commentService = commentService;
        this.userService = userService;
    }

    // ---------- feed + keyword search ----------
    @GetMapping
    public String list(@RequestParam(required = false) String keyword, Model model) {
        List<Announcement> announcements = announcementService.search(keyword);

        Map<Long, List<Comment>> comments = new LinkedHashMap<>();
        for (Announcement a : announcements) {
            comments.put(a.getId(), commentService.findByAnnouncement(a));
        }

        model.addAttribute("announcements", announcements);
        model.addAttribute("comments", comments);
        model.addAttribute("keyword", keyword);
        return "announcements-list";
    }

    // ---------- teacher: create ----------
    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("announcement", new Announcement());
        model.addAttribute("formTitle", "New Announcement");
        model.addAttribute("formAction", "/announcements/new");
        return "announcements-form";
    }

    @PostMapping("/new")
    public String create(@RequestParam String title,
                         @RequestParam String content,
                         Principal principal,
                         Model model,
                         RedirectAttributes redirect) {

        String error = validate(title, content);
        if (error != null) {
            return backToForm(title, content, "New Announcement", "/announcements/new", error, model);
        }

        Announcement a = new Announcement();
        a.setTitle(title.trim());
        a.setContent(content.trim());
        announcementService.save(a, userService.getByEmail(principal.getName()));

        redirect.addFlashAttribute("message", "Announcement posted.");
        return "redirect:/announcements";
    }

    // ---------- teacher: edit ----------
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("announcement", announcementService.findById(id));
        model.addAttribute("formTitle", "Edit Announcement");
        model.addAttribute("formAction", "/announcements/" + id + "/edit");
        return "announcements-form";
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id,
                         @RequestParam String title,
                         @RequestParam String content,
                         Model model,
                         RedirectAttributes redirect) {

        String error = validate(title, content);
        if (error != null) {
            return backToForm(title, content, "Edit Announcement", "/announcements/" + id + "/edit", error, model);
        }

        Announcement a = announcementService.findById(id);
        a.setTitle(title.trim());
        a.setContent(content.trim());
        announcementService.save(a, null);

        redirect.addFlashAttribute("message", "Announcement updated.");
        return "redirect:/announcements";
    }

    // ---------- teacher: delete ----------
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        announcementService.delete(id);
        redirect.addFlashAttribute("message", "Announcement deleted.");
        return "redirect:/announcements";
    }

    // ---------- everyone: discussion box ----------
    @PostMapping("/{id}/comments")
    public String addComment(@PathVariable Long id,
                             @RequestParam String text,
                             Principal principal,
                             RedirectAttributes redirect) {

        if (text.isBlank()) {
            redirect.addFlashAttribute("error", "Comment cannot be empty.");
        } else if (text.trim().length() > 500) {
            redirect.addFlashAttribute("error", "Comment must be 500 characters or fewer.");
        } else {
            commentService.add(id, text, userService.getByEmail(principal.getName()));
        }
        return "redirect:/announcements";
    }

    // ---------- helpers ----------
    private String validate(String title, String content) {
        if (title.isBlank() || content.isBlank()) return "Title and content are required.";
        if (title.trim().length() > 255) return "Title must be 255 characters or fewer.";
        if (content.trim().length() > 2000) return "Content must be 2000 characters or fewer.";
        return null;
    }

    private String backToForm(String title, String content, String formTitle,
                              String formAction, String error, Model model) {
        Announcement a = new Announcement();
        a.setTitle(title);
        a.setContent(content);
        model.addAttribute("announcement", a);
        model.addAttribute("formTitle", formTitle);
        model.addAttribute("formAction", formAction);
        model.addAttribute("error", error);
        return "announcements-form";
    }
}