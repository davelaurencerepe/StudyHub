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

import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.AnnouncementService;
import com.studyhub.studyhub.service.AssignmentService;
import com.studyhub.studyhub.service.MaterialService;
import com.studyhub.studyhub.service.StudyClassService;
import com.studyhub.studyhub.service.UserService;

@Controller
@RequestMapping("/classes")
public class StudyClassController {

    private final StudyClassService studyClassService;
    private final UserService userService;
    private final AnnouncementService announcementService;
    private final AssignmentService assignmentService;
    private final MaterialService materialService;

    public StudyClassController(StudyClassService studyClassService,
                                UserService userService,
                                AnnouncementService announcementService,
                                AssignmentService assignmentService,
                                MaterialService materialService) {
        this.studyClassService = studyClassService;
        this.userService = userService;
        this.announcementService = announcementService;
        this.assignmentService = assignmentService;
        this.materialService = materialService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String needClass,
                       Principal principal,
                       Model model) {
        User user = userService.getByEmail(principal.getName());
        List<StudyClass> classes = studyClassService.findClassesForUser(user);
        Map<Long, Long> studentCounts = studyClassService.countStudentsByClasses(classes);

        model.addAttribute("classes", classes);
        model.addAttribute("studentCounts", studentCounts);
        if ("1".equals(needClass) && user.getRole() == Role.TEACHER && classes.isEmpty()) {
            model.addAttribute("warning",
                    "Create your first class below to generate a class code before posting announcements, assignments, or materials.");
        }
        return "classes-list";
    }

    @GetMapping("/new")
    public String newForm() {
        return "classes-form";
    }

    @PostMapping("/new")
    public String create(@RequestParam String name,
                         @RequestParam(required = false) String section,
                         @RequestParam(required = false) String description,
                         Principal principal,
                         Model model,
                         RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        try {
            StudyClass created = studyClassService.createClass(teacher, name, section, description);
            redirect.addFlashAttribute("message",
                    "Class created! Share code " + created.getJoinCode() + " with your students so they can join.");
            return "redirect:/classes/" + created.getId();
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("name", name);
            model.addAttribute("section", section);
            model.addAttribute("description", description);
            return "classes-form";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Principal principal, Model model) {
        User user = userService.getByEmail(principal.getName());
        StudyClass sc = studyClassService.findByIdForUser(id, user);
        List<StudyClass> single = List.of(sc);

        model.addAttribute("studyClass", sc);
        model.addAttribute("announcements", announcementService.findByClasses(single));
        model.addAttribute("assignments", assignmentService.findFilteredForClasses(user, single, "all", null));
        model.addAttribute("materials", materialService.findByClasses(single));

        if (user.getRole() == Role.TEACHER) {
            model.addAttribute("enrolledStudents", studyClassService.getEnrolledStudents(sc));
        }
        return "classes-detail";
    }

    @PostMapping("/{id}/regenerate-code")
    public String regenerateCode(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        StudyClass updated = studyClassService.regenerateJoinCode(id, teacher);
        redirect.addFlashAttribute("message", "New class code generated: " + updated.getJoinCode());
        return "redirect:/classes/" + id;
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        studyClassService.deleteClass(id, teacher);
        redirect.addFlashAttribute("message", "Class deleted.");
        return "redirect:/classes";
    }

    @PostMapping("/join")
    public String join(@RequestParam String code,
                       @RequestParam(defaultValue = "classes") String returnTo,
                       Principal principal,
                       RedirectAttributes redirect) {
        User student = userService.getByEmail(principal.getName());
        try {
            StudyClass joined = studyClassService.joinByCode(student, code);
            redirect.addFlashAttribute("message", "Joined " + joined.getDisplayLabel() + "!");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        if ("dashboard".equals(returnTo)) {
            return "redirect:/dashboard";
        }
        return "redirect:/classes";
    }

    @PostMapping("/{id}/leave")
    public String leave(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        User student = userService.getByEmail(principal.getName());
        studyClassService.leaveClass(student, id);
        redirect.addFlashAttribute("message", "You left the class.");
        return "redirect:/classes";
    }
}
