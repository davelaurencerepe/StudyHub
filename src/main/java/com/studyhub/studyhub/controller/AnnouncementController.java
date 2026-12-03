package com.studyhub.studyhub.controller;

import java.security.Principal;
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
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.AnnouncementService;
import com.studyhub.studyhub.service.CommentService;
import com.studyhub.studyhub.service.StudyClassService;
import com.studyhub.studyhub.service.UserService;

@Controller
@RequestMapping("/announcements")
public class AnnouncementController {

    private final AnnouncementService announcementService;
    private final CommentService commentService;
    private final UserService userService;
    private final StudyClassService studyClassService;

    public AnnouncementController(AnnouncementService announcementService,
                                  CommentService commentService,
                                  UserService userService,
                                  StudyClassService studyClassService) {
        this.announcementService = announcementService;
        this.commentService = commentService;
        this.userService = userService;
        this.studyClassService = studyClassService;
    }

    // ---------- feed + class filter + keyword search ----------
    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Long classId,
                       Principal principal,
                       Model model) {
        User currentUser = userService.getByEmail(principal.getName());
        List<StudyClass> allUserClasses = studyClassService.findClassesForUser(currentUser);
        List<StudyClass> allowedClasses = studyClassService.resolveAllowedClasses(currentUser, classId);

        List<Announcement> announcements = announcementService.searchForClasses(allowedClasses, keyword);
        Map<Long, List<CommentService.CommentThread>> commentThreads =
                commentService.findThreadsByAnnouncements(announcements);

        model.addAttribute("announcements", announcements);
        model.addAttribute("commentThreads", commentThreads);
        model.addAttribute("classes", allUserClasses);
        model.addAttribute("selectedClassId", classId);
        model.addAttribute("keyword", keyword);
        model.addAttribute("currentUserId", currentUser.getId());
        return "announcements-list";
    }

    // ---------- teacher: create ----------
    @GetMapping("/new")
    public String newForm(@RequestParam(required = false) Long classId,
                          Principal principal,
                          Model model) {
        User teacher = userService.getByEmail(principal.getName());
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);
        if (classes.isEmpty()) {
            return "redirect:/classes?needClass=1";
        }
        Announcement a = new Announcement();
        if (classId != null) {
            a.setStudyClass(studyClassService.findOwnedByTeacher(classId, teacher));
        }
        model.addAttribute("announcement", a);
        model.addAttribute("classes", classes);
        model.addAttribute("formTitle", "New Announcement");
        model.addAttribute("formAction", "/announcements/new");
        return "announcements-form";
    }

    @PostMapping("/new")
    public String create(@RequestParam(required = false) Long classId,
                         @RequestParam String title,
                         @RequestParam String content,
                         @RequestParam(defaultValue = "false") boolean pinned,
                         Principal principal,
                         Model model,
                         RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);
        if (classes.isEmpty()) {
            return "redirect:/classes?needClass=1";
        }

        String error = validate(title, content, classId);
        if (error != null) {
            return backToForm(title, content, pinned, classId, classes,
                    "New Announcement", "/announcements/new", error, model);
        }

        StudyClass sc = studyClassService.findOwnedByTeacher(classId, teacher);
        Announcement a = new Announcement();
        a.setTitle(title.trim());
        a.setContent(content.trim());
        a.setPinned(pinned);
        a.setStudyClass(sc);
        announcementService.save(a, teacher);

        redirect.addFlashAttribute("message", "Announcement posted.");
        return "redirect:/announcements";
    }

    // ---------- teacher: edit ----------
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Principal principal, Model model) {
        User teacher = userService.getByEmail(principal.getName());
        Announcement a = announcementService.findById(id);
        studyClassService.verifyAccess(a.getStudyClass(), teacher);

        model.addAttribute("announcement", a);
        model.addAttribute("classes", studyClassService.findClassesForUser(teacher));
        model.addAttribute("formTitle", "Edit Announcement");
        model.addAttribute("formAction", "/announcements/" + id + "/edit");
        return "announcements-form";
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id,
                         @RequestParam(required = false) Long classId,
                         @RequestParam String title,
                         @RequestParam String content,
                         @RequestParam(defaultValue = "false") boolean pinned,
                         Principal principal,
                         Model model,
                         RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        Announcement a = announcementService.findById(id);
        studyClassService.verifyAccess(a.getStudyClass(), teacher);
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);

        String error = validate(title, content, classId);
        if (error != null) {
            return backToForm(title, content, pinned, classId, classes,
                    "Edit Announcement", "/announcements/" + id + "/edit", error, model);
        }

        StudyClass sc = studyClassService.findOwnedByTeacher(classId, teacher);
        a.setTitle(title.trim());
        a.setContent(content.trim());
        a.setPinned(pinned);
        a.setStudyClass(sc);
        announcementService.save(a, null);

        redirect.addFlashAttribute("message", "Announcement updated.");
        return "redirect:/announcements";
    }

    // ---------- teacher: delete ----------
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        Announcement a = announcementService.findById(id);
        studyClassService.verifyAccess(a.getStudyClass(), teacher);
        announcementService.delete(id);
        redirect.addFlashAttribute("message", "Announcement deleted.");
        return "redirect:/announcements";
    }

    // ---------- everyone: discussion box & replies ----------
    @PostMapping("/{id}/comments")
    public String addComment(@PathVariable Long id,
                             @RequestParam String text,
                             @RequestParam(required = false) Long parentCommentId,
                             @RequestParam(required = false) String keyword,
                             @RequestParam(required = false) Long classId,
                             Principal principal,
                             RedirectAttributes redirect) {
        User user = userService.getByEmail(principal.getName());
        Announcement a = announcementService.findById(id);
        studyClassService.verifyAccess(a.getStudyClass(), user);

        if (text.isBlank()) {
            redirect.addFlashAttribute("error", "Comment cannot be empty.");
        } else if (text.trim().length() > 500) {
            redirect.addFlashAttribute("error", "Comment must be 500 characters or fewer.");
        } else {
            commentService.add(id, text, user, parentCommentId);
            if (parentCommentId != null) {
                redirect.addFlashAttribute("expandedCommentIds", commentService.findAncestorIds(parentCommentId));
                return redirectToComment(parentCommentId, keyword, classId, redirect);
            }
        }
        return redirectToAnnouncement(id, keyword, classId, redirect);
    }

    @PostMapping("/{id}/comments/{commentId}/delete")
    public String deleteComment(@PathVariable Long id,
                                @PathVariable Long commentId,
                                @RequestParam(required = false) String keyword,
                                @RequestParam(required = false) Long classId,
                                Principal principal,
                                RedirectAttributes redirect) {
        User currentUser = userService.getByEmail(principal.getName());
        Announcement a = announcementService.findById(id);
        studyClassService.verifyAccess(a.getStudyClass(), currentUser);
        commentService.delete(commentId, currentUser);
        redirect.addFlashAttribute("message", "Comment deleted.");
        return redirectToAnnouncement(id, keyword, classId, redirect);
    }

    // ---------- helpers ----------
    private String redirectToAnnouncement(Long id, String keyword, Long classId, RedirectAttributes redirect) {
        if (keyword != null && !keyword.isBlank()) {
            redirect.addAttribute("keyword", keyword);
        }
        if (classId != null) {
            redirect.addAttribute("classId", classId);
        }
        return "redirect:/announcements#announcement-" + id;
    }

    private String redirectToComment(Long commentId, String keyword, Long classId, RedirectAttributes redirect) {
        if (keyword != null && !keyword.isBlank()) {
            redirect.addAttribute("keyword", keyword);
        }
        if (classId != null) {
            redirect.addAttribute("classId", classId);
        }
        return "redirect:/announcements#comment-" + commentId;
    }

    private String validate(String title, String content, Long classId) {
        if (classId == null) return "Please select a class.";
        if (title.isBlank() || content.isBlank()) return "Title and content are required.";
        if (title.trim().length() > 255) return "Title must be 255 characters or fewer.";
        if (content.trim().length() > 2000) return "Content must be 2000 characters or fewer.";
        return null;
    }

    private String backToForm(String title, String content, boolean pinned, Long classId,
                              List<StudyClass> classes, String formTitle,
                              String formAction, String error, Model model) {
        Announcement a = new Announcement();
        a.setTitle(title);
        a.setContent(content);
        a.setPinned(pinned);
        if (classId != null) {
            classes.stream().filter(c -> c.getId().equals(classId)).findFirst().ifPresent(a::setStudyClass);
        }
        model.addAttribute("announcement", a);
        model.addAttribute("classes", classes);
        model.addAttribute("formTitle", formTitle);
        model.addAttribute("formAction", formAction);
        model.addAttribute("error", error);
        return "announcements-form";
    }
}