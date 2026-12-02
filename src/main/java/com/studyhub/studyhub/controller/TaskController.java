package com.studyhub.studyhub.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.AssignmentService;
import com.studyhub.studyhub.service.StudyClassService;
import com.studyhub.studyhub.service.TaskStatusService;
import com.studyhub.studyhub.service.UserService;

@Controller
public class TaskController {

    private final TaskStatusService taskStatusService;
    private final UserService userService;
    private final AssignmentService assignmentService;
    private final StudyClassService studyClassService;

    public TaskController(TaskStatusService taskStatusService,
                          UserService userService,
                          AssignmentService assignmentService,
                          StudyClassService studyClassService) {
        this.taskStatusService = taskStatusService;
        this.userService = userService;
        this.assignmentService = assignmentService;
        this.studyClassService = studyClassService;
    }

    /**
     * Assignments require a file upload (or quiz submission); direct blind toggling is disabled.
     */
    @PostMapping("/tasks/{assignmentId}/toggle")
    public String toggle(@PathVariable Long assignmentId,
                         org.springframework.web.servlet.mvc.support.RedirectAttributes redirect) {
        redirect.addFlashAttribute("error",
                "Please submit your assignment file (or complete the quiz) to mark it completed.");
        return "redirect:/assignments/" + assignmentId;
    }
}