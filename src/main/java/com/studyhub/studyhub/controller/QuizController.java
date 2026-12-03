package com.studyhub.studyhub.controller;

import java.security.Principal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.AssignmentType;
import com.studyhub.studyhub.model.IntegrityEventType;
import com.studyhub.studyhub.model.QuestionType;
import com.studyhub.studyhub.model.QuizQuestion;
import com.studyhub.studyhub.model.QuizSubmission;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.AssignmentService;
import com.studyhub.studyhub.service.QuizService;
import com.studyhub.studyhub.service.StudyClassService;
import com.studyhub.studyhub.service.TaskStatusService;
import com.studyhub.studyhub.service.UserService;

@Controller
@RequestMapping("/assignments")
public class QuizController {

    public record ProctorPayload(String eventType, String detail) {}

    private final AssignmentService assignmentService;
    private final QuizService quizService;
    private final StudyClassService studyClassService;
    private final TaskStatusService taskStatusService;
    private final UserService userService;

    public QuizController(AssignmentService assignmentService,
                          QuizService quizService,
                          StudyClassService studyClassService,
                          TaskStatusService taskStatusService,
                          UserService userService) {
        this.assignmentService = assignmentService;
        this.quizService = quizService;
        this.studyClassService = studyClassService;
        this.taskStatusService = taskStatusService;
        this.userService = userService;
    }

    // ---------- teacher: MS Forms-style quiz builder ----------
    @GetMapping("/quiz/new")
    public String newQuizForm(@RequestParam(required = false) Long classId,
                              Principal principal,
                              Model model) {
        User teacher = userService.getByEmail(principal.getName());
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);
        if (classes.isEmpty()) {
            return "redirect:/classes?needClass=1";
        }
        model.addAttribute("classes", classes);
        model.addAttribute("selectedClassId", classId);
        return "quiz-form";
    }

    @PostMapping("/quiz/new")
    public String createQuiz(@RequestParam(required = false) Long classId,
                             @RequestParam String title,
                             @RequestParam(required = false) String description,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime dueTime,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate closeDate,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime closeTime,
                             @RequestParam(required = false) Integer timeLimitHours,
                             @RequestParam(required = false) Integer timeLimitMinutes,
                             @RequestParam(name = "prompts", required = false) List<String> prompts,
                             @RequestParam(name = "questionTypes", required = false) List<String> questionTypes,
                             @RequestParam(name = "optionAs", required = false) List<String> optionAs,
                             @RequestParam(name = "optionBs", required = false) List<String> optionBs,
                             @RequestParam(name = "optionCs", required = false) List<String> optionCs,
                             @RequestParam(name = "optionDs", required = false) List<String> optionDs,
                             @RequestParam(name = "correctAnswers", required = false) List<String> correctAnswers,
                             @RequestParam(name = "points", required = false) List<Integer> points,
                             Principal principal,
                             Model model,
                             RedirectAttributes redirect) {
        User teacher = userService.getByEmail(principal.getName());
        List<StudyClass> classes = studyClassService.findClassesForUser(teacher);
        if (classes.isEmpty()) {
            return "redirect:/classes?needClass=1";
        }

        if (classId == null || title.isBlank() || dueDate == null) {
            return backToQuizForm(classId, title, description, dueDate, dueTime, closeDate, closeTime,
                    timeLimitHours, timeLimitMinutes, classes, "Class, title, and due date are required.", model);
        }
        if (title.trim().length() > 255) {
            return backToQuizForm(classId, title, description, dueDate, dueTime, closeDate, closeTime,
                    timeLimitHours, timeLimitMinutes, classes, "Title must be 255 characters or fewer.", model);
        }

        Integer totalLimitMinutes;
        try {
            totalLimitMinutes = Assignment.resolveTimeLimitMinutes(timeLimitHours, timeLimitMinutes);
        } catch (IllegalArgumentException e) {
            return backToQuizForm(classId, title, description, dueDate, dueTime, closeDate, closeTime,
                    timeLimitHours, timeLimitMinutes, classes, e.getMessage(), model);
        }

        LocalDateTime closeAt;
        try {
            closeAt = Assignment.resolveCloseAt(dueDate, dueTime, closeDate, closeTime);
        } catch (IllegalArgumentException e) {
            return backToQuizForm(classId, title, description, dueDate, dueTime, closeDate, closeTime,
                    timeLimitHours, timeLimitMinutes, classes, e.getMessage(), model);
        }

        List<QuizService.QuestionInput> inputs = parseQuestions(
                prompts, questionTypes, optionAs, optionBs, optionCs, optionDs, correctAnswers, points);
        if (inputs.isEmpty()) {
            return backToQuizForm(classId, title, description, dueDate, dueTime, closeDate, closeTime,
                    timeLimitHours, timeLimitMinutes, classes, "Please add at least one question to the quiz.", model);
        }

        StudyClass sc = studyClassService.findOwnedByTeacher(classId, teacher);

        Assignment quiz = new Assignment();
        quiz.setTitle(title.trim());
        quiz.setDescription(description == null || description.isBlank() ? null : description.trim());
        quiz.setDueDate(dueDate);
        quiz.setDueTime(dueTime);
        quiz.setCloseAt(closeAt);
        quiz.setType(AssignmentType.QUIZ);
        quiz.setTimeLimitMinutes(totalLimitMinutes);
        quiz.setStudyClass(sc);

        try {
            Assignment saved = assignmentService.save(quiz, teacher);
            quizService.saveQuizQuestions(saved, inputs);
            redirect.addFlashAttribute("message", "Quiz form created with " + inputs.size() + " question(s).");
            return "redirect:/assignments/" + saved.getId();
        } catch (IllegalArgumentException e) {
            if (quiz.getId() != null) {
                assignmentService.delete(quiz.getId());
            }
            return backToQuizForm(classId, title, description, dueDate, dueTime, closeDate, closeTime,
                    timeLimitHours, timeLimitMinutes, classes, e.getMessage(), model);
        }
    }

    // ---------- student: fullscreen quiz runner ----------
    @GetMapping("/{id}/quiz")
    public String takeQuiz(@PathVariable Long id,
                           Principal principal,
                           Model model,
                           RedirectAttributes redirect) {
        User student = userService.getByEmail(principal.getName());
        Assignment assignment = assignmentService.findById(id);
        studyClassService.verifyAccess(assignment.getStudyClass(), student);

        if (!assignment.isQuiz()) {
            return "redirect:/assignments/" + id;
        }
        if (quizService.getSubmission(assignment, student).isPresent()) {
            return "redirect:/assignments/" + id;
        }
        if (assignment.isClosed()) {
            redirect.addFlashAttribute("error", "This quiz is closed and no longer accepting submissions.");
            return "redirect:/assignments/" + id;
        }

        List<QuizQuestion> questions = quizService.getQuestions(assignment);
        Optional<LocalDateTime> existingStart = taskStatusService.getQuizStartedAt(student, assignment);
        boolean alreadyStarted = existingStart.isPresent();
        LocalDateTime startedAt = existingStart.orElseGet(LocalDateTime::now);

        Long remainingSeconds = null;
        if (assignment.hasTimeLimit()) {
            long totalSeconds = assignment.getTimeLimitMinutes() * 60L;
            if (alreadyStarted) {
                long elapsed = Math.max(0L, Duration.between(startedAt, LocalDateTime.now()).getSeconds());
                remainingSeconds = Math.max(0L, totalSeconds - elapsed);
            } else {
                remainingSeconds = totalSeconds;
            }
        }

        model.addAttribute("assignment", assignment);
        model.addAttribute("questions", questions);
        model.addAttribute("alreadyStarted", alreadyStarted);
        model.addAttribute("startedAt", startedAt.toString());
        model.addAttribute("remainingSeconds", remainingSeconds);
        return "quiz-take";
    }

    @PostMapping("/{id}/quiz/start")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> startQuiz(@PathVariable Long id, Principal principal) {
        User student = userService.getByEmail(principal.getName());
        Assignment assignment = assignmentService.findById(id);
        studyClassService.verifyAccess(assignment.getStudyClass(), student);

        if (!assignment.isQuiz()) {
            return ResponseEntity.badRequest().body(Map.of("ok", false));
        }
        if (assignment.isClosed()) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", "This quiz is closed."));
        }

        LocalDateTime start = taskStatusService.startOrGetQuizStart(student, assignment);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("startedAt", start.toString());
        if (assignment.hasTimeLimit()) {
            long totalSeconds = assignment.getTimeLimitMinutes() * 60L;
            long elapsed = Math.max(0L, Duration.between(start, LocalDateTime.now()).getSeconds());
            body.put("remainingSeconds", Math.max(0L, totalSeconds - elapsed));
        }
        return ResponseEntity.ok(body);
    }

    @PostMapping("/{id}/quiz/proctor")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> logProctorEvent(@PathVariable Long id,
                                                               @RequestBody ProctorPayload payload,
                                                               Principal principal) {
        User student = userService.getByEmail(principal.getName());
        Assignment assignment = assignmentService.findById(id);
        studyClassService.verifyAccess(assignment.getStudyClass(), student);

        if (!assignment.isQuiz() || payload == null || payload.eventType() == null) {
            return ResponseEntity.badRequest().body(Map.of("ok", false));
        }

        IntegrityEventType type;
        try {
            type = IntegrityEventType.valueOf(payload.eventType().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false));
        }

        quizService.logIntegrityEvent(assignment, student, type, payload.detail());
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @PostMapping("/{id}/quiz/submit")
    public String submitQuiz(@PathVariable Long id,
                             @RequestParam(required = false) String startedAt,
                             @RequestParam Map<String, String> allParams,
                             Principal principal,
                             RedirectAttributes redirect) {
        User student = userService.getByEmail(principal.getName());
        Assignment assignment = assignmentService.findById(id);
        studyClassService.verifyAccess(assignment.getStudyClass(), student);

        if (!assignment.isQuiz()) {
            return "redirect:/assignments/" + id;
        }
        if (assignment.isClosed()) {
            redirect.addFlashAttribute("error", "This quiz is closed and no longer accepting submissions.");
            return "redirect:/assignments/" + id;
        }

        Map<Long, String> answers = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : allParams.entrySet()) {
            if (entry.getKey().startsWith("answer_")) {
                try {
                    Long qId = Long.parseLong(entry.getKey().substring("answer_".length()));
                    answers.put(qId, entry.getValue());
                } catch (NumberFormatException ignored) {
                    // ignore malformed keys
                }
            }
        }

        LocalDateTime start = taskStatusService.getQuizStartedAt(student, assignment).orElse(null);
        if (start == null && startedAt != null && !startedAt.isBlank()) {
            try {
                start = LocalDateTime.parse(startedAt);
            } catch (Exception ignored) {
                start = LocalDateTime.now();
            }
        }

        try {
            QuizSubmission sub = quizService.submitQuiz(assignment, student, answers, start);
            redirect.addFlashAttribute("message",
                    "Quiz submitted! Your score: " + sub.getScore() + " / " + sub.getMaxScore()
                            + " (" + sub.getPercentScore() + "%).");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/assignments/" + id;
    }

    private List<QuizService.QuestionInput> parseQuestions(List<String> prompts,
                                                           List<String> questionTypes,
                                                           List<String> optionAs,
                                                           List<String> optionBs,
                                                           List<String> optionCs,
                                                           List<String> optionDs,
                                                           List<String> correctAnswers,
                                                           List<Integer> points) {
        List<QuizService.QuestionInput> list = new ArrayList<>();
        if (prompts == null) {
            return list;
        }
        for (int i = 0; i < prompts.size(); i++) {
            String prompt = prompts.get(i);
            String typeRaw = at(questionTypes, i);
            QuestionType qType = "SHORT_ANSWER".equalsIgnoreCase(typeRaw)
                    ? QuestionType.SHORT_ANSWER
                    : QuestionType.MULTIPLE_CHOICE;
            int pts = (points != null && i < points.size() && points.get(i) != null) ? points.get(i) : 1;

            list.add(new QuizService.QuestionInput(
                    prompt,
                    qType,
                    at(optionAs, i),
                    at(optionBs, i),
                    at(optionCs, i),
                    at(optionDs, i),
                    at(correctAnswers, i),
                    pts
            ));
        }
        return list;
    }

    private String at(List<String> list, int idx) {
        if (list == null || idx < 0 || idx >= list.size()) {
            return null;
        }
        return list.get(idx);
    }

    private String backToQuizForm(Long classId, String title, String description, LocalDate dueDate,
                                  LocalTime dueTime, LocalDate closeDate, LocalTime closeTime,
                                  Integer timeLimitHours, Integer timeLimitMinutes,
                                  List<StudyClass> classes, String error, Model model) {
        model.addAttribute("classes", classes);
        model.addAttribute("selectedClassId", classId);
        model.addAttribute("title", title);
        model.addAttribute("description", description);
        model.addAttribute("dueDate", dueDate);
        model.addAttribute("dueTime", dueTime);
        model.addAttribute("closeDate", closeDate);
        model.addAttribute("closeTime", closeTime);
        model.addAttribute("timeLimitHours", timeLimitHours);
        model.addAttribute("timeLimitMinutes", timeLimitMinutes);
        model.addAttribute("error", error);
        return "quiz-form";
    }
}
