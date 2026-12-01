package com.studyhub.studyhub.controller;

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

    public AuthController(UserService userService) {
        this.userService = userService;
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
                           Model model) {

        model.addAttribute("name", name);
        model.addAttribute("email", email);
        model.addAttribute("role", role);

        if (name.isBlank() || email.isBlank() || password.isBlank()) {
            model.addAttribute("error", "Please fill in all fields.");
            return "register";
        }
        if (!email.contains("@")) {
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
        if (userService.emailExists(email.trim().toLowerCase())) {
            model.addAttribute("error", "That email is already registered.");
            return "register";
        }

        Role userRole = "TEACHER".equalsIgnoreCase(role) ? Role.TEACHER : Role.STUDENT;
        userService.registerUser(name.trim(), email.trim().toLowerCase(), password, userRole);
        return "redirect:/login?registered";
    }
}