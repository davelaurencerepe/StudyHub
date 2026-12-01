package com.studyhub.studyhub.controller;

import java.security.Principal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.AnnouncementService;
import com.studyhub.studyhub.service.AssignmentService;
import com.studyhub.studyhub.service.MaterialService;
import com.studyhub.studyhub.service.TaskStatusService;
import com.studyhub.studyhub.service.UserService;

@Controller
public class DashboardController {

    public record TeacherAssignmentSummary(
            Assignment assignment,
            long doneCount,
            long studentCount,
            long daysLeft,
            boolean overdue,
            int percent) {}

    private final UserService userService;
    private final AnnouncementService announcementService;
    private final AssignmentService assignmentService;
    private final TaskStatusService taskStatusService;
    private final MaterialService materialService;

    public DashboardController(UserService userService,
                               AnnouncementService announcementService,
                               AssignmentService assignmentService,
                               TaskStatusService taskStatusService,
                               MaterialService materialService) {
        this.userService = userService;
        this.announcementService = announcementService;
        this.assignmentService = assignmentService;
        this.taskStatusService = taskStatusService;
        this.materialService = materialService;
    }

    @GetMapping("/")
    public String root() {
        return "redirect:/dashboard";
    }

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        User user = userService.getByEmail(principal.getName());

        model.addAttribute("user", user);
        model.addAttribute("announcements", announcementService.findLatest(3));
        model.addAttribute("materials", materialService.findLatest(3));

        if (user.getRole() == Role.TEACHER) {
            long studentCount = userService.countStudents();
            LocalDate today = LocalDate.now();
            List<TeacherAssignmentSummary> summaries = assignmentService.findAll().stream()
                    .limit(5)
                    .map(a -> {
                        long doneCount = taskStatusService.countDoneForAssignment(a);
                        long daysLeft = ChronoUnit.DAYS.between(today, a.getDueDate());
                        int percent = studentCount == 0 ? 0 : (int) (doneCount * 100 / studentCount);
                        return new TeacherAssignmentSummary(a, doneCount, studentCount, daysLeft, daysLeft < 0, percent);
                    })
                    .toList();

            model.addAttribute("studentCount", studentCount);
            model.addAttribute("assignmentCount", taskStatusService.countTotal());
            model.addAttribute("announcementCount", announcementService.count());
            model.addAttribute("materialCount", materialService.count());
            model.addAttribute("teacherAssignments", summaries);
        } else {
            long total = taskStatusService.countTotal();
            long done = taskStatusService.countDone(user);
            model.addAttribute("total", total);
            model.addAttribute("done", done);
            model.addAttribute("pendingCount", Math.max(0, total - done));
            model.addAttribute("percent", taskStatusService.progressPercent(user));
            model.addAttribute("overdueCount", assignmentService.countOverdue(user));
            model.addAttribute("upcoming", assignmentService.findPendingForDashboard(user, 5));
        }

        return "dashboard";
    }
}
