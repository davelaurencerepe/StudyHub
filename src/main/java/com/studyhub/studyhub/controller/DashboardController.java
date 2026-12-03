package com.studyhub.studyhub.controller;

import java.security.Principal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.AnnouncementService;
import com.studyhub.studyhub.service.AssignmentService;
import com.studyhub.studyhub.service.MaterialService;
import com.studyhub.studyhub.service.StudyClassService;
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
    private final StudyClassService studyClassService;
    private final AnnouncementService announcementService;
    private final AssignmentService assignmentService;
    private final TaskStatusService taskStatusService;
    private final MaterialService materialService;

    public DashboardController(UserService userService,
                               StudyClassService studyClassService,
                               AnnouncementService announcementService,
                               AssignmentService assignmentService,
                               TaskStatusService taskStatusService,
                               MaterialService materialService) {
        this.userService = userService;
        this.studyClassService = studyClassService;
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
        List<StudyClass> classes = studyClassService.findClassesForUser(user);

        model.addAttribute("user", user);
        model.addAttribute("classes", classes);
        model.addAttribute("announcements", announcementService.findLatestForClasses(classes, 3));
        model.addAttribute("materials", materialService.findLatestForClasses(classes, 3));

        if (user.getRole() == Role.TEACHER) {
            long studentCount = studyClassService.countUniqueStudents(classes);
            Map<Long, Long> classStudentCounts = studyClassService.countStudentsByClasses(classes);
            LocalDate today = LocalDate.now();
            List<Assignment> allAssignments = assignmentService.findByClasses(classes);
            List<Assignment> topAssignments = allAssignments.stream().limit(5).toList();
            Map<Long, Long> doneCounts = taskStatusService.countDoneByAssignments(topAssignments);

            List<TeacherAssignmentSummary> summaries = topAssignments.stream()
                    .map(a -> {
                        long doneCount = doneCounts.getOrDefault(a.getId(), 0L);
                        long classStudents = a.getStudyClass() != null
                                ? classStudentCounts.getOrDefault(a.getStudyClass().getId(), 0L)
                                : 0L;
                        long daysLeft = ChronoUnit.DAYS.between(today, a.getDueDate());
                        int percent = classStudents == 0 ? 0 : (int) (doneCount * 100 / classStudents);
                        return new TeacherAssignmentSummary(a, doneCount, classStudents, daysLeft, a.isPastDue(), percent);
                    })
                    .toList();

            model.addAttribute("classCount", classes.size());
            model.addAttribute("studentCount", studentCount);
            model.addAttribute("assignmentCount", allAssignments.size());
            model.addAttribute("announcementCount", announcementService.countByClasses(classes));
            model.addAttribute("materialCount", materialService.countByClasses(classes));
            model.addAttribute("teacherAssignments", summaries);
            model.addAttribute("classStudentCounts", classStudentCounts);
        } else {
            List<AssignmentService.AssignmentView> allViews =
                    assignmentService.findFilteredForClasses(user, classes, "all", null);
            long total = allViews.size();
            long done = allViews.stream().filter(AssignmentService.AssignmentView::isDone).count();
            long pendingCount = Math.max(0, total - done);
            int percent = total == 0 ? 0 : (int) (done * 100 / total);
            long overdueCount = allViews.stream().filter(AssignmentService.AssignmentView::isOverdue).count();
            List<AssignmentService.AssignmentView> upcoming = allViews.stream()
                    .filter(v -> !v.isDone())
                    .limit(5)
                    .toList();

            model.addAttribute("total", total);
            model.addAttribute("done", done);
            model.addAttribute("pendingCount", pendingCount);
            model.addAttribute("percent", percent);
            model.addAttribute("overdueCount", overdueCount);
            model.addAttribute("upcoming", upcoming);
        }

        return "dashboard";
    }
}
