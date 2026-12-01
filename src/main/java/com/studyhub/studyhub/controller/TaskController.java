package com.studyhub.studyhub.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.TaskStatusService;
import com.studyhub.studyhub.service.UserService;

@Controller
public class TaskController {

    private final TaskStatusService taskStatusService;
    private final UserService userService;

    public TaskController(TaskStatusService taskStatusService, UserService userService) {
        this.taskStatusService = taskStatusService;
        this.userService = userService;
    }

    /** Student ticks or unticks a task, then returns to the originating view. */
    @PostMapping("/tasks/{assignmentId}/toggle")
    public String toggle(@PathVariable Long assignmentId,
                         @RequestParam(defaultValue = "all") String status,
                         @RequestParam(defaultValue = "assignments") String returnTo,
                         Principal principal) {

        User user = userService.getByEmail(principal.getName());
        if (user.getRole() == Role.STUDENT) {   // teachers don't have a checklist
            taskStatusService.toggle(user, assignmentId);
        }
        if ("dashboard".equals(returnTo)) {
            return "redirect:/dashboard";
        }
        return "redirect:/assignments?status=" + status;
    }
}