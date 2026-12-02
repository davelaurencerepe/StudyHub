package com.studyhub.studyhub.controller;

import java.security.Principal;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.UserService;

@ControllerAdvice
public class CurrentUserAdvice {

    private final UserService userService;

    public CurrentUserAdvice(UserService userService) {
        this.userService = userService;
    }

    @ModelAttribute("currentUser")
    public User currentUser(Principal principal) {
        if (principal == null) {
            return null;
        }
        try {
            return userService.getByEmail(principal.getName());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
