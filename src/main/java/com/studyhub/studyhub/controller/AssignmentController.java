package com.studyhub.studyhub.controller;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.AssignmentType;
import com.studyhub.studyhub.model.QuizSubmission;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.AssignmentService;
import com.studyhub.studyhub.service.FileStorageService;
import com.studyhub.studyhub.service.QuizService;
import com.studyhub.studyhub.service.StudyClassService;
import com.studyhub.studyhub.service.TaskStatusService;
import com.studyhub.studyhub.service.UserService;

@Controller
@RequestMapping("/assignments")
public class AssignmentController {

    private final AssignmentService assignmentService;
    private final TaskStatusService taskStatusService;
    private final UserService userService;
    private final StudyClassService studyClassService;
    private final QuizService quizService;
    private final FileStorageService fileStorageService;

    public AssignmentController(AssignmentService assignmentService,
                                TaskStatusService taskStatusService,
                                UserService userService,
                                StudyClassService studyClassService,
                                QuizService quizService,
                                FileStorageService fileStorageService) {
        this.assignmentService = assignmentService;
        this.taskStatusService = taskStatusService;
        this.userService = userService;
        this.studyClassService = studyClassService;
        this.quizService = quizService;
        this.fileStorageService = fileStorageService;
    }

    // ---------- checklist + class filter + search ----------
    @GetMapping
    public String list(@RequestParam(defaultValue = "all") String status,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Long classId,
                       Principal principal,
                       Model model) {
        User user = userService.getByEmail(principal.getName());
        List<StudyClass> allUserClasses = studyClassService.findClassesForUser(user);
        List<StudyClass> allowedClasses = studyClassService.resolveAllowedClasses(user, classId);
        List<AssignmentService.AssignmentView> items =
                assignmentService.findFilteredForClasses(user, allowedClasses, status, keyword);

        model.addAttribute("items", items);
        model.addAttribute("classes", allUserClasses);
        model.addAttribute("selectedClassId", classId);
        model.addAttribute("status", status);
        model.addAttribute("keyword", keyword);

        if (user.getRole() == Role.TEACHER) {
            List<Assignment> assignments = items.stream()
                    .map(AssignmentService.AssignmentView::getAssignment)
                    .toList();
            model.addAttribute("doneCounts", taskStatusService.countDoneByAssignments(assignments));
            model.addAttribute("classStudentCounts", studyClassService.countStudentsByClasses(allowedClasses));
        }

        return "assignments-list";
    }

    // ---------- detail / submissions / quiz report ----------
    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Principal principal, Model model) {
        User user = userService.getByEmail(principal.getName());
        Assignment assignment = assignmentService.findById(id);
        studyClassService.verifyAccess(assignment.getStudyClass(), user);

        long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), assignment.getDueDate());
        model.addAttribute("assignment", assignment);
        model.addAttribute("daysLeft", daysLeft);

        if (assignment.isQuiz()) {
            model.addAttribute("questions", quizService.getQuestions(assignment));
            if (user.getRole() == Role.TEACHER) {
                List<User> classStudents = assignment.getStudyClass() != null
                        ? studyClassService.getEnrolledStudents(assignment.getStudyClass())
                        : List.of();
                model.addAttribute("quizReport", quizService.getTeacherReport(assignment, classStudents));
            } else {
                QuizSubmission submission = quizService.getSubmission(assignment, user).orElse(null);
                model.addAttribute("quizSubmission", submission);
                if (submission != null) {
                    model.addAttribute("quizAnswers", quizService.getAnswers(submission));
                }
            }
            return "assignments-detail";
        }

        if (user.getRole() == Role.TEACHER) {
            List<User> classStudents = assignment.getStudyClass() != null
                    ? studyClassService.getEnrolledStudents(assignment.getStudyClass())
                    : List.of();
            List<AssignmentService.StudentProgressRow> studentRows =
                    assignmentService.getStudentProgress(assignment, classStudents);
            long doneCount = studentRows.stream().filter(AssignmentService.StudentProgressRow::done).count();
            long studentCount = studentRows.size();
            int percent = studentCount == 0 ? 0 : (int) (doneCount * 100 / studentCount);

            model.addAttribute("studentRows", studentRows);
            model.addAttribute("doneCount", doneCount);
            model.addAttribute("studentCount", studentCount);
            model.addAttribute("percent", percent);
        } else {
            TaskStatus taskStatus = taskStatusService.findByStudentAndAssignment(user, assignment).orElse(null);
            model.addAttribute("taskStatus", taskStatus);
            model.addAttribute("done", taskStatus != null && taskStatus.isDone());
        }

        return "assignments-detail";
    }

    // ---------- student: file and/or link submission & undo ----------
    @PostMapping("/{id}/submit")
    public String submitFile(@PathVariable Long id,
                             @RequestParam(value = "file", required = false) MultipartFile file,
                             @RequestParam(required = false) String link,
                             @RequestParam(required = false) String linkDescription,
                             @RequestParam(required = false) String note,
                             Principal principal,
                             RedirectAttributes redirect) {
        User student = userService.getByEmail(principal.getName());
        Assignment assignment = assignmentService.findById(id);
        studyClassService.verifyAccess(assignment.getStudyClass(), student);

        try {
            if (link == null && linkDescription == null) {
                taskStatusService.submitFile(student, assignment, file, note);
            } else if (linkDescription == null) {
                taskStatusService.submitFile(student, assignment, file, link, note);
            } else {
                taskStatusService.submitFile(student, assignment, file, link, linkDescription, note);
            }
            redirect.addFlashAttribute("message", "Assignment submitted successfully.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/assignments/" + id;
    }

    @PostMapping("/{id}/unsubmit")
    public String unsubmit(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        User student = userService.getByEmail(principal.getName());
        Assignment assignment = assignmentService.findById(id);
        studyClassService.verifyAccess(assignment.getStudyClass(), student);

        try {
            taskStatusService.unsubmit(student, assignment);
            redirect.addFlashAttribute("message", "Submission undone. Upload a file or attach a link when ready.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/assignments/" + id;
    }

    @GetMapping("/{id}/submission/{statusId}/download")
    public ResponseEntity<Resource> downloadSubmission(@PathVariable Long id,
                                                       @PathVariable Long statusId,
                                                       Principal principal) {
        User user = userService.getByEmail(principal.getName());
        Assignment assignment = assignmentService.findById(id);
        studyClassService.verifyAccess(assignment.getStudyClass(), user);

        TaskStatus status = taskStatusService.findById(statusId);
        if (!status.getAssignment().getId().equals(id) || !status.hasFile()) {
            return ResponseEntity.notFound().build();
        }
        if (user.getRole() == Role.STUDENT && !status.getStudent().getId().equals(user.getId())) {
            throw new AccessDeniedException("You can only download your own submission.");
        }

        Resource resource = fileStorageService.load(status.getStoredFileName());
        String type = status.getContentType() != null
                ? status.getContentType()
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(status.getOriginalFileName(), StandardCharsets.UTF_8)
                                .build().toString())
                .body(resource);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String submissionTooLarge(RedirectAttributes redirect) {
        redirect.addFlashAttribute("error", "Uploaded file is too large (limit is 10 MB). You can attach a link instead for larger files.");
        return "redirect:/assignments";
    }

    // ---------- teacher: create standard task assignment ----------
    @GetMapping("/new")
    public String newForm(@RequestParam(required = false) Long classId,
                          Principal principal,
                          Model model) {
        User teacher = userService.getByEmail(principal.getName());
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);
        if (classes.isEmpty()) {
            return "redirect:/classes?needClass=1";
        }
        Assignment a = new Assignment();
        if (classId != null) {
            a.setStudyClass(studyClassService.findOwnedByTeacher(classId, teacher));
        }
        model.addAttribute("assignment", a);
        model.addAttribute("classes", classes);
        model.addAttribute("formTitle", "New Assignment");
        model.addAttribute("formAction", "/assignments/new");
        return "assignments-form";
    }

    @PostMapping("/new")
    public String create(@RequestParam(required = false) Long classId,
                         @RequestParam String title,
                         @RequestParam(required = false) String description,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime dueTime,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closeDate,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime closeTime,
                         Principal principal,
                         Model model,
                         RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);
        if (classes.isEmpty()) {
            return "redirect:/classes?needClass=1";
        }

        String error = validate(title, description, dueDate, classId);
        LocalDateTime closeAt = null;
        if (error == null) {
            try {
                closeAt = Assignment.resolveCloseAt(dueDate, dueTime, closeDate, closeTime);
            } catch (IllegalArgumentException e) {
                error = e.getMessage();
            }
        }
        if (error != null) {
            return backToForm(title, description, dueDate, dueTime, closeDate, closeTime, classId,
                    false, null, null, classes, "New Assignment", "/assignments/new", error, model);
        }

        StudyClass sc = studyClassService.findOwnedByTeacher(classId, teacher);
        Assignment a = new Assignment();
        a.setTitle(title.trim());
        a.setDescription(normalizeDescription(description));
        a.setDueDate(dueDate);
        a.setDueTime(dueTime);
        a.setCloseAt(closeAt);
        a.setType(AssignmentType.TASK);
        a.setStudyClass(sc);
        assignmentService.save(a, teacher);

        redirect.addFlashAttribute("message", "Assignment added.");
        return "redirect:/assignments";
    }

    // ---------- teacher: edit ----------
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Principal principal, Model model) {
        User teacher = userService.getByEmail(principal.getName());
        Assignment a = assignmentService.findById(id);
        studyClassService.verifyAccess(a.getStudyClass(), teacher);

        model.addAttribute("assignment", a);
        model.addAttribute("classes", studyClassService.findClassesForUser(teacher));
        model.addAttribute("formTitle", a.isQuiz() ? "Edit Quiz Details" : "Edit Assignment");
        model.addAttribute("formAction", "/assignments/" + id + "/edit");
        return "assignments-form";
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id,
                         @RequestParam(required = false) Long classId,
                         @RequestParam String title,
                         @RequestParam(required = false) String description,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime dueTime,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closeDate,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime closeTime,
                         @RequestParam(required = false) Integer timeLimitHours,
                         @RequestParam(required = false) Integer timeLimitMinutes,
                         Principal principal,
                         Model model,
                         RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        Assignment a = assignmentService.findById(id);
        studyClassService.verifyAccess(a.getStudyClass(), teacher);
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);

        String error = validate(title, description, dueDate, classId);
        Integer totalLimitMinutes = null;
        if (error == null && a.isQuiz()) {
            try {
                totalLimitMinutes = Assignment.resolveTimeLimitMinutes(timeLimitHours, timeLimitMinutes);
            } catch (IllegalArgumentException e) {
                error = e.getMessage();
            }
        }
        LocalDateTime closeAt = null;
        if (error == null) {
            try {
                closeAt = Assignment.resolveCloseAt(dueDate, dueTime, closeDate, closeTime);
            } catch (IllegalArgumentException e) {
                error = e.getMessage();
            }
        }
        if (error != null) {
            return backToForm(title, description, dueDate, dueTime, closeDate, closeTime, classId, a.isQuiz(),
                    timeLimitHours, timeLimitMinutes, classes,
                    a.isQuiz() ? "Edit Quiz Details" : "Edit Assignment",
                    "/assignments/" + id + "/edit", error, model);
        }

        StudyClass sc = studyClassService.findOwnedByTeacher(classId, teacher);
        a.setTitle(title.trim());
        a.setDescription(normalizeDescription(description));
        a.setDueDate(dueDate);
        a.setDueTime(dueTime);
        a.setCloseAt(closeAt);
        a.setStudyClass(sc);
        if (a.isQuiz()) {
            a.setTimeLimitMinutes(totalLimitMinutes);
        }
        assignmentService.save(a, null);

        redirect.addFlashAttribute("message", "Assignment updated.");
        return "redirect:/assignments";
    }

    // ---------- teacher: delete ----------
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        Assignment a = assignmentService.findById(id);
        studyClassService.verifyAccess(a.getStudyClass(), teacher);
        assignmentService.delete(id);
        redirect.addFlashAttribute("message", "Assignment deleted.");
        return "redirect:/assignments";
    }

    // ---------- helpers ----------
    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }

    private String validate(String title, String description, LocalDate dueDate, Long classId) {
        if (classId == null) return "Please select a class.";
        if (title.isBlank()) return "Title is required.";
        if (title.trim().length() > 255) return "Title must be 255 characters or fewer.";
        if (dueDate == null) return "Please choose a due date.";
        if (description != null && description.trim().length() > 1000) {
            return "Description must be 1000 characters or fewer.";
        }
        return null;
    }

    private String backToForm(String title, String description, LocalDate dueDate,
                              LocalTime dueTime, LocalDate closeDate, LocalTime closeTime,
                              Long classId, boolean isQuiz, Integer timeLimitHours, Integer timeLimitMinutes,
                              List<StudyClass> classes, String formTitle,
                              String formAction, String error, Model model) {
        Assignment a = new Assignment();
        a.setTitle(title);
        a.setDescription(description);
        a.setDueDate(dueDate);
        a.setDueTime(dueTime);
        a.setType(isQuiz ? AssignmentType.QUIZ : AssignmentType.TASK);
        if (classId != null) {
            classes.stream().filter(c -> c.getId().equals(classId)).findFirst().ifPresent(a::setStudyClass);
        }
        model.addAttribute("assignment", a);
        model.addAttribute("dueTime", dueTime);
        model.addAttribute("closeDate", closeDate);
        model.addAttribute("closeTime", closeTime);
        model.addAttribute("timeLimitHours", timeLimitHours);
        model.addAttribute("timeLimitMinutes", timeLimitMinutes);
        model.addAttribute("classes", classes);
        model.addAttribute("formTitle", formTitle);
        model.addAttribute("formAction", formAction);
        model.addAttribute("error", error);
        return "assignments-form";
    }
}
