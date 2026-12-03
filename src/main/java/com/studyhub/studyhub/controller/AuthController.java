package com.studyhub.studyhub.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.service.UserService;

@Controller
public class AuthController {

    private final UserService userService;
    private final String teacherCode;

    public AuthController(UserService userService,
                          @Value("${studyhub.teacher-code:}") String teacherCode) {
        this.userService = userService;
        this.teacherCode = teacherCode;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";   // reads ?error and ?logout in the template
    }

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String name,
                           @RequestParam String email,
                           @RequestParam String password,
                           @RequestParam String confirmPassword,
                           @RequestParam(defaultValue = "STUDENT") String role,
                           @RequestParam(required = false) String teacherAccessCode,
                           Model model) {

        model.addAttribute("name", name);
        model.addAttribute("email", email);
        model.addAttribute("role", role);

        if (name.isBlank() || email.isBlank() || password.isBlank()) {
            model.addAttribute("error", "Please fill in all fields.");
            return "register";
        }
        String normalizedEmail = email.trim().toLowerCase();
        if (!normalizedEmail.contains("@") || !normalizedEmail.contains(".")) {
            model.addAttribute("error", "Please enter a valid email address.");
            return "register";
        }
        if (password.length() < 6) {
            model.addAttribute("error", "Password must be at least 6 characters.");
            return "register";
        }
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Passwords do not match.");
            return "register";
        }
        if (userService.emailExists(normalizedEmail)) {
            model.addAttribute("error", "That email is already registered.");
            return "register";
        }

        if ("TEACHER".equalsIgnoreCase(role)) {
            if (!isValidTeacherCode(teacherAccessCode)) {
                model.addAttribute("error", "Invalid teacher access code.");
                return "register";
            }
            userService.registerUser(name.trim(), normalizedEmail, password, Role.TEACHER);
        } else {
            userService.registerStudent(name.trim(), normalizedEmail, password);
        }
        return "redirect:/login?registered";
    }

    private boolean isValidTeacherCode(String provided) {
        if (teacherCode == null || teacherCode.isBlank() || provided == null || provided.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                teacherCode.trim().getBytes(StandardCharsets.UTF_8),
                provided.trim().getBytes(StandardCharsets.UTF_8));
    }
}