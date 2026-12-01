package com.studyhub.studyhub.controller;

import java.security.Principal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.AssignmentService;
import com.studyhub.studyhub.service.UserService;

@Controller
@RequestMapping("/assignments")
public class AssignmentController {

    private final AssignmentService assignmentService;
    private final UserService userService;

    public AssignmentController(AssignmentService assignmentService, UserService userService) {
        this.assignmentService = assignmentService;
        this.userService = userService;
    }

    // ---------- checklist + filter (status = all | done | pending) ----------
    @GetMapping
    public String list(@RequestParam(defaultValue = "all") String status,
                       Principal principal,
                       Model model) {
        User user = userService.getByEmail(principal.getName());
        model.addAttribute("items", assignmentService.findAllWithStatus(user, status));
        model.addAttribute("status", status);
        return "assignments-list";
    }

    // ---------- teacher: create ----------
    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("assignment", new Assignment());
        model.addAttribute("formTitle", "New Assignment");
        model.addAttribute("formAction", "/assignments/new");
        return "assignments-form";
    }

    @PostMapping("/new")
    public String create(@RequestParam String title,
                         @RequestParam(required = false) String description,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                         Principal principal,
                         Model model,
                         RedirectAttributes redirect) {

        String error = validate(title, description, dueDate);
        if (error != null) {
            return backToForm(title, description, dueDate, "New Assignment", "/assignments/new", error, model);
        }

        Assignment a = new Assignment();
        a.setTitle(title.trim());
        a.setDescription(description == null ? null : description.trim());
        a.setDueDate(dueDate);
        assignmentService.save(a, userService.getByEmail(principal.getName()));

        redirect.addFlashAttribute("message", "Assignment added.");
        return "redirect:/assignments";
    }

    // ---------- teacher: edit ----------
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("assignment", assignmentService.findById(id));
        model.addAttribute("formTitle", "Edit Assignment");
        model.addAttribute("formAction", "/assignments/" + id + "/edit");
        return "assignments-form";
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id,
                         @RequestParam String title,
                         @RequestParam(required = false) String description,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                         Model model,
                         RedirectAttributes redirect) {

        String error = validate(title, description, dueDate);
        if (error != null) {
            return backToForm(title, description, dueDate, "Edit Assignment",
                    "/assignments/" + id + "/edit", error, model);
        }

        Assignment a = assignmentService.findById(id);
        a.setTitle(title.trim());
        a.setDescription(description == null ? null : description.trim());
        a.setDueDate(dueDate);
        assignmentService.save(a, null);

        redirect.addFlashAttribute("message", "Assignment updated.");
        return "redirect:/assignments";
    }

    // ---------- teacher: delete ----------
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        assignmentService.delete(id);
        redirect.addFlashAttribute("message", "Assignment deleted.");
        return "redirect:/assignments";
    }

    // ---------- helpers ----------
    private String validate(String title, String description, LocalDate dueDate) {
        if (title.isBlank()) return "Title is required.";
        if (title.trim().length() > 255) return "Title must be 255 characters or fewer.";
        if (dueDate == null) return "Please choose a due date.";
        if (description != null && description.trim().length() > 1000) {
            return "Description must be 1000 characters or fewer.";
        }
        return null;
    }

    private String backToForm(String title, String description, LocalDate dueDate,
                              String formTitle, String formAction, String error, Model model) {
        Assignment a = new Assignment();
        a.setTitle(title);
        a.setDescription(description);
        a.setDueDate(dueDate);
        model.addAttribute("assignment", a);
        model.addAttribute("formTitle", formTitle);
        model.addAttribute("formAction", formAction);
        model.addAttribute("error", error);
        return "assignments-form";
    }
}