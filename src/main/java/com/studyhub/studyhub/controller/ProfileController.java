package com.studyhub.studyhub.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.UserService;

@Controller
@RequestMapping("/profile")
public class ProfileController {

    private final UserService userService;

    public ProfileController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String view(Principal principal, Model model) {
        model.addAttribute("user", userService.getByEmail(principal.getName()));
        return "profile";
    }

    @PostMapping("/name")
    public String updateName(@RequestParam String name,
                             Principal principal,
                             RedirectAttributes redirect) {
        User user = userService.getByEmail(principal.getName());
        try {
            userService.updateName(user, name);
            redirect.addFlashAttribute("message", "Display name updated.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/profile";
    }

    @PostMapping("/password")
    public String changePassword(@RequestParam String currentPassword,
                                 @RequestParam String newPassword,
                                 @RequestParam String confirmPassword,
                                 Principal principal,
                                 RedirectAttributes redirect) {
        if (!newPassword.equals(confirmPassword)) {
            redirect.addFlashAttribute("error", "New passwords do not match.");
            return "redirect:/profile";
        }
        User user = userService.getByEmail(principal.getName());
        try {
            userService.changePassword(user, currentPassword, newPassword);
            redirect.addFlashAttribute("message", "Password updated successfully.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/profile";
    }
}
