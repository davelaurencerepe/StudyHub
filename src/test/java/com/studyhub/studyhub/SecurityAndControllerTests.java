package com.studyhub.studyhub;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.studyhub.studyhub.config.SecurityConfig;
import com.studyhub.studyhub.controller.AnnouncementController;
import com.studyhub.studyhub.controller.AssignmentController;
import com.studyhub.studyhub.controller.AuthController;
import com.studyhub.studyhub.controller.CurrentUserAdvice;
import com.studyhub.studyhub.controller.DashboardController;
import com.studyhub.studyhub.controller.GlobalExceptionHandler;
import com.studyhub.studyhub.controller.MaterialController;
import com.studyhub.studyhub.controller.ProfileController;
import com.studyhub.studyhub.controller.QuizController;
import com.studyhub.studyhub.controller.StudyClassController;
import com.studyhub.studyhub.controller.TaskController;
import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.AssignmentType;
import com.studyhub.studyhub.model.Comment;
import com.studyhub.studyhub.model.IntegrityEventType;
import com.studyhub.studyhub.model.Material;
import com.studyhub.studyhub.model.QuestionType;
import com.studyhub.studyhub.model.QuizQuestion;
import com.studyhub.studyhub.model.QuizSubmission;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.service.AnnouncementService;
import com.studyhub.studyhub.service.AssignmentService;
import com.studyhub.studyhub.service.CommentService;
import com.studyhub.studyhub.service.FileStorageService;
import com.studyhub.studyhub.service.MaterialService;
import com.studyhub.studyhub.service.QuizService;
import com.studyhub.studyhub.service.StudyClassService;
import com.studyhub.studyhub.service.TaskStatusService;
import com.studyhub.studyhub.service.UserService;

@WebMvcTest(controllers = {
        AuthController.class,
        DashboardController.class,
        StudyClassController.class,
        AnnouncementController.class,
        AssignmentController.class,
        QuizController.class,
        TaskController.class,
        MaterialController.class,
        ProfileController.class,
        CurrentUserAdvice.class,
        GlobalExceptionHandler.class
})
@Import(SecurityConfig.class)
@TestPropertySource(properties = "studyhub.teacher-code=TEACH2026")
class SecurityAndControllerTests {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private UserService userService;
    @MockitoBean private StudyClassService studyClassService;
    @MockitoBean private AnnouncementService announcementService;
    @MockitoBean private CommentService commentService;
    @MockitoBean private AssignmentService assignmentService;
    @MockitoBean private TaskStatusService taskStatusService;
    @MockitoBean private QuizService quizService;
    @MockitoBean private MaterialService materialService;
    @MockitoBean private FileStorageService fileStorageService;

    @Test
    void unauthenticatedDashboardRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void loginAndRegisterPagesRender() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isOk()).andExpect(view().name("login"));
        mockMvc.perform(get("/register")).andExpect(status().isOk()).andExpect(view().name("register"));
    }

    @Test
    void teacherRegistrationRequiresValidTeacherAccessCode() throws Exception {
        when(userService.emailExists("alice@studyhub.com")).thenReturn(false);

        // Wrong or missing code -> blocked on register page
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("name", "Alice")
                        .param("email", "alice@studyhub.com")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123")
                        .param("role", "TEACHER")
                        .param("teacherAccessCode", "WRONGCODE"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeExists("error"));

        verify(userService, never()).registerUser(any(), any(), any(), any());

        // Student signup works without a teacher code
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("name", "Bob")
                        .param("email", "bob@studyhub.com")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123")
                        .param("role", "STUDENT"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered"));

        verify(userService).registerStudent("Bob", "bob@studyhub.com", "secret123");

        // Valid teacher access code -> creates TEACHER account
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("name", "Prof. Alice")
                        .param("email", "alice@studyhub.com")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123")
                        .param("role", "TEACHER")
                        .param("teacherAccessCode", "TEACH2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered"));

        verify(userService).registerUser("Prof. Alice", "alice@studyhub.com", "secret123", Role.TEACHER);
    }

    @Test
    void studentCannotAccessTeacherRoutes() throws Exception {
        mockMvc.perform(get("/assignments/new").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/assignments/quiz/new").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/classes/new").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherWithNoClassesIsRedirectedToCreateClassFirst() throws Exception {
        User teacher = makeUser(1L, "teacher@studyhub.com", Role.TEACHER);
        when(userService.getByEmail("teacher@studyhub.com")).thenReturn(teacher);
        when(studyClassService.findClassesForUser(teacher)).thenReturn(List.of());

        mockMvc.perform(get("/assignments/new").with(user("teacher@studyhub.com").roles("TEACHER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/classes?needClass=1"));
        mockMvc.perform(get("/assignments/quiz/new").with(user("teacher@studyhub.com").roles("TEACHER")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/classes?needClass=1"));
    }

    @Test
    void postWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/assignments/new")
                        .with(user("teacher@studyhub.com").roles("TEACHER"))
                        .param("classId", "100")
                        .param("title", "Homework 1")
                        .param("dueDate", "2026-12-20"))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherCanCreateQuizFormAndStudentCanTakeAndLogProctoring() throws Exception {
        User teacher = makeUser(1L, "teacher@studyhub.com", Role.TEACHER);
        User student = makeUser(2L, "student@studyhub.com", Role.STUDENT);
        StudyClass sc = makeClass(100L, teacher, "K4M9P2");

        Assignment quiz = new Assignment();
        quiz.setId(50L);
        quiz.setTitle("Midterm Quiz");
        quiz.setDueDate(LocalDate.of(2026, 12, 11));
        quiz.setType(AssignmentType.QUIZ);
        quiz.setStudyClass(sc);

        QuizQuestion q = new QuizQuestion();
        q.setId(99L);
        q.setAssignment(quiz);
        q.setQuestionOrder(1);
        q.setPrompt("What is Java?");
        q.setQuestionType(QuestionType.MULTIPLE_CHOICE);
        q.setOptionA("Language");
        q.setOptionB("Coffee");
        q.setCorrectAnswer("A");
        q.setPoints(5);

        when(userService.getByEmail("teacher@studyhub.com")).thenReturn(teacher);
        when(userService.getByEmail("student@studyhub.com")).thenReturn(student);
        when(studyClassService.findClassesForUser(teacher)).thenReturn(List.of(sc));
        when(studyClassService.findOwnedByTeacher(100L, teacher)).thenReturn(sc);
        when(assignmentService.save(any(Assignment.class), eq(teacher))).thenReturn(quiz);
        when(assignmentService.findById(50L)).thenReturn(quiz);
        when(quizService.getSubmission(quiz, student)).thenReturn(Optional.empty());
        when(quizService.getQuestions(quiz)).thenReturn(List.of(q));

        mockMvc.perform(get("/assignments/quiz/new").with(user("teacher@studyhub.com").roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(view().name("quiz-form"));

        mockMvc.perform(post("/assignments/quiz/new")
                        .with(user("teacher@studyhub.com").roles("TEACHER"))
                        .with(csrf())
                        .param("classId", "100")
                        .param("title", "Midterm Quiz")
                        .param("dueDate", "2026-12-11")
                        .param("prompts", "What is Java?")
                        .param("questionTypes", "MULTIPLE_CHOICE")
                        .param("optionAs", "Language")
                        .param("optionBs", "Coffee")
                        .param("correctAnswers", "A")
                        .param("points", "5"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/50"));

        mockMvc.perform(get("/assignments/50/quiz").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(view().name("quiz-take"))
                .andExpect(content().string(containsString("December 11, 2026")))
                .andExpect(content().string(containsString("Start Quiz in Fullscreen")));

        mockMvc.perform(post("/assignments/50/quiz/proctor")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"COPY_ATTEMPT\",\"detail\":\"What is Java?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));

        verify(quizService).logIntegrityEvent(quiz, student, IntegrityEventType.COPY_ATTEMPT, "What is Java?");

        QuizSubmission sub = new QuizSubmission();
        sub.setScore(5);
        sub.setMaxScore(5);
        when(quizService.submitQuiz(eq(quiz), eq(student), any(), any())).thenReturn(sub);

        mockMvc.perform(post("/assignments/50/quiz/submit")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf())
                        .param("answer_99", "A"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/50"));
    }

    @Test
    void studentCanSubmitFileAndUnsubmitAndCannotBlindToggle() throws Exception {
        User teacher = makeUser(1L, "teacher@studyhub.com", Role.TEACHER);
        User student = makeUser(2L, "student@studyhub.com", Role.STUDENT);
        StudyClass sc = makeClass(100L, teacher, "K4M9P2");

        Assignment task = new Assignment();
        task.setId(20L);
        task.setTitle("Lab Report");
        task.setDueDate(LocalDate.of(2026, 12, 11));
        task.setType(AssignmentType.TASK);
        task.setStudyClass(sc);

        when(userService.getByEmail("student@studyhub.com")).thenReturn(student);
        when(assignmentService.findById(20L)).thenReturn(task);

        MockMultipartFile file = new MockMultipartFile(
                "file", "report.pdf", "application/pdf",
                "%PDF-1.4\nreport".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/assignments/20/submit")
                        .file(file)
                        .param("note", "Attached")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/20"));

        verify(taskStatusService).submitFile(eq(student), eq(task), any(), eq("Attached"));

        mockMvc.perform(post("/assignments/20/unsubmit")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/20"));

        verify(taskStatusService).unsubmit(student, task);

        mockMvc.perform(post("/tasks/20/toggle")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/20"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    void mainPagesRenderSidebarDueDatesInWordsAndQuizReport() throws Exception {
        User student = makeUser(2L, "student@studyhub.com", Role.STUDENT);
        User teacher = makeUser(1L, "teacher@studyhub.com", Role.TEACHER);
        StudyClass sc = makeClass(100L, teacher, "K4M9P2");

        Announcement ann = new Announcement();
        ann.setId(10L);
        ann.setTitle("Welcome");
        ann.setContent("First day");
        ann.setPinned(true);
        ann.setAuthor(teacher);
        ann.setStudyClass(sc);
        ann.setPostedAt(LocalDateTime.now());

        Comment c = new Comment();
        c.setId(5L);
        c.setAuthor(student);
        c.setAnnouncement(ann);
        c.setText("Thanks!");
        c.setCreatedAt(LocalDateTime.now());

        Comment reply = new Comment();
        reply.setId(6L);
        reply.setAuthor(teacher);
        reply.setAnnouncement(ann);
        reply.setParentComment(c);
        reply.setText("You are welcome!");
        reply.setCreatedAt(LocalDateTime.now());

        Assignment asgn = new Assignment();
        asgn.setId(20L);
        asgn.setTitle("Essay 1");
        asgn.setDueDate(LocalDate.of(2026, 12, 11));
        asgn.setType(AssignmentType.TASK);
        asgn.setCreatedBy(teacher);
        asgn.setStudyClass(sc);

        Assignment quiz = new Assignment();
        quiz.setId(50L);
        quiz.setTitle("Quiz 1");
        quiz.setDueDate(LocalDate.of(2026, 12, 15));
        quiz.setType(AssignmentType.QUIZ);
        quiz.setCreatedBy(teacher);
        quiz.setStudyClass(sc);

        Material mat = new Material();
        mat.setId(30L);
        mat.setTitle("Syllabus");
        mat.setOriginalFileName("syllabus.pdf");
        mat.setContentType("application/pdf");
        mat.setFileSize(2048L);
        mat.setUploadedBy(teacher);
        mat.setStudyClass(sc);
        mat.setUploadedAt(LocalDateTime.now());

        when(userService.getByEmail("student@studyhub.com")).thenReturn(student);
        when(userService.getByEmail("teacher@studyhub.com")).thenReturn(teacher);

        when(studyClassService.findClassesForUser(student)).thenReturn(List.of(sc));
        when(studyClassService.findClassesForUser(teacher)).thenReturn(List.of(sc));
        when(studyClassService.resolveAllowedClasses(student, null)).thenReturn(List.of(sc));
        when(studyClassService.resolveAllowedClasses(teacher, null)).thenReturn(List.of(sc));
        when(studyClassService.findByIdForUser(100L, teacher)).thenReturn(sc);
        when(studyClassService.findByIdForUser(100L, student)).thenReturn(sc);
        when(studyClassService.getEnrolledStudents(sc)).thenReturn(List.of(student));
        when(studyClassService.countStudentsByClasses(List.of(sc))).thenReturn(Map.of(100L, 1L));
        when(studyClassService.countUniqueStudents(List.of(sc))).thenReturn(1L);

        when(announcementService.findLatestForClasses(List.of(sc), 3)).thenReturn(List.of(ann));
        when(announcementService.findByClasses(List.of(sc))).thenReturn(List.of(ann));
        when(announcementService.searchForClasses(List.of(sc), null)).thenReturn(List.of(ann));
        when(announcementService.findById(10L)).thenReturn(ann);
        when(commentService.findThreadsByAnnouncements(List.of(ann))).thenReturn(Map.of(
                10L, List.of(new CommentService.CommentThread(
                        c, List.of(new CommentService.CommentThread(reply, List.of()))))));

        when(materialService.findLatestForClasses(List.of(sc), 3)).thenReturn(List.of(mat));
        when(materialService.findByClasses(List.of(sc))).thenReturn(List.of(mat));
        when(materialService.searchForClasses(List.of(sc), null)).thenReturn(List.of(mat));

        AssignmentService.AssignmentView view = new AssignmentService.AssignmentView(asgn, false, 8);
        when(assignmentService.findByClasses(List.of(sc))).thenReturn(List.of(asgn));
        when(assignmentService.findFilteredForClasses(student, List.of(sc), "all", null)).thenReturn(List.of(view));
        when(assignmentService.findFilteredForClasses(teacher, List.of(sc), "all", null)).thenReturn(List.of(view));
        when(assignmentService.findById(20L)).thenReturn(asgn);
        when(assignmentService.findById(50L)).thenReturn(quiz);
        when(assignmentService.getStudentProgress(asgn, List.of(student)))
                .thenReturn(List.of(new AssignmentService.StudentProgressRow(student, false, new TaskStatus(student, asgn, false))));
        when(taskStatusService.countDoneByAssignments(List.of(asgn))).thenReturn(Map.of(20L, 0L));
        when(taskStatusService.findByStudentAndAssignment(student, asgn)).thenReturn(Optional.empty());
        when(quizService.getQuestions(quiz)).thenReturn(List.of());
        when(quizService.getTeacherReport(quiz, List.of(student)))
                .thenReturn(new QuizService.TeacherQuizReport(1, 5, 0, 1, 0.0, 0, List.of()));

        when(commentService.findAncestorIds(5L)).thenReturn(Set.of(5L));

        mockMvc.perform(get("/dashboard").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(view().name("dashboard"))
                .andExpect(content().string(containsString("December 11, 2026")));
        mockMvc.perform(get("/announcements").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(view().name("announcements-list"))
                .andExpect(content().string(containsString("Today at ")))
                .andExpect(content().string(containsString("reply-form-5")))
                .andExpect(content().string(containsString("View 1 reply")))
                .andExpect(content().string(containsString("replies-5")))
                .andExpect(content().string(containsString("You are welcome!")));
        mockMvc.perform(post("/announcements/10/comments")
                        .with(user("teacher@studyhub.com").roles("TEACHER"))
                        .with(csrf())
                        .param("parentCommentId", "5")
                        .param("text", "Glad to help"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/announcements#comment-5"))
                .andExpect(flash().attributeExists("expandedCommentIds"));
        verify(commentService).add(10L, "Glad to help", teacher, 5L);
        mockMvc.perform(get("/assignments").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(view().name("assignments-list"))
                .andExpect(content().string(containsString("Past Due")))
                .andExpect(content().string(containsString("December 11, 2026")));
        mockMvc.perform(get("/assignments/20").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(view().name("assignments-detail"))
                .andExpect(content().string(containsString("Submit Assignment")));
        mockMvc.perform(get("/assignments/50").with(user("teacher@studyhub.com").roles("TEACHER")))
                .andExpect(status().isOk()).andExpect(view().name("assignments-detail"))
                .andExpect(content().string(containsString("Student Scores &amp; Integrity Monitoring")));
        mockMvc.perform(get("/classes/100").with(user("teacher@studyhub.com").roles("TEACHER")))
                .andExpect(status().isOk()).andExpect(view().name("classes-detail"))
                .andExpect(content().string(containsString("December 11, 2026")));
        mockMvc.perform(get("/materials").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(view().name("materials-list"))
                .andExpect(content().string(containsString("table-mobile-cards")))
                .andExpect(content().string(containsString("Syllabus")));
        mockMvc.perform(get("/classes").with(user("teacher@studyhub.com").roles("TEACHER")))
                .andExpect(status().isOk()).andExpect(view().name("classes-list"))
                .andExpect(content().string(containsString("K4M9P2")));
        mockMvc.perform(get("/profile").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk()).andExpect(view().name("profile"))
                .andExpect(content().string(containsString("student@studyhub.com")));
    }

    @Test
    void timedQuizPersistsLimitStartsTimerAndSubmitsPartialAnswers() throws Exception {
        User teacher = makeUser(1L, "teacher@studyhub.com", Role.TEACHER);
        User student = makeUser(2L, "student@studyhub.com", Role.STUDENT);
        StudyClass sc = makeClass(100L, teacher, "K4M9P2");

        Assignment quiz = new Assignment();
        quiz.setId(50L);
        quiz.setTitle("Timed Quiz");
        quiz.setDueDate(LocalDate.of(2026, 12, 11));
        quiz.setType(AssignmentType.QUIZ);
        quiz.setTimeLimitMinutes(90);
        quiz.setStudyClass(sc);

        QuizQuestion q1 = new QuizQuestion();
        q1.setId(99L);
        q1.setAssignment(quiz);
        q1.setQuestionOrder(1);
        q1.setPrompt("What is 2 + 2?");
        q1.setQuestionType(QuestionType.MULTIPLE_CHOICE);
        q1.setOptionA("4");
        q1.setOptionB("5");
        q1.setCorrectAnswer("A");
        q1.setPoints(5);

        LocalDateTime startedAt = LocalDateTime.now().minusSeconds(30);

        when(userService.getByEmail("teacher@studyhub.com")).thenReturn(teacher);
        when(userService.getByEmail("student@studyhub.com")).thenReturn(student);
        when(studyClassService.findClassesForUser(teacher)).thenReturn(List.of(sc));
        when(studyClassService.findOwnedByTeacher(100L, teacher)).thenReturn(sc);
        when(assignmentService.save(argThat(a -> a != null && Integer.valueOf(90).equals(a.getTimeLimitMinutes())), eq(teacher)))
                .thenReturn(quiz);
        when(assignmentService.findById(50L)).thenReturn(quiz);
        when(quizService.getSubmission(quiz, student)).thenReturn(Optional.empty());
        when(quizService.getQuestions(quiz)).thenReturn(List.of(q1));
        when(taskStatusService.getQuizStartedAt(student, quiz)).thenReturn(Optional.empty(), Optional.of(startedAt));
        when(taskStatusService.startOrGetQuizStart(student, quiz)).thenReturn(startedAt);

        mockMvc.perform(post("/assignments/quiz/new")
                        .with(user("teacher@studyhub.com").roles("TEACHER"))
                        .with(csrf())
                        .param("classId", "100")
                        .param("title", "Timed Quiz")
                        .param("dueDate", "2026-12-11")
                        .param("timeLimitHours", "1")
                        .param("timeLimitMinutes", "30")
                        .param("prompts", "What is 2 + 2?")
                        .param("questionTypes", "MULTIPLE_CHOICE")
                        .param("optionAs", "4")
                        .param("optionBs", "5")
                        .param("correctAnswers", "A")
                        .param("points", "5"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/50"));

        mockMvc.perform(get("/assignments/50/quiz").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(view().name("quiz-take"))
                .andExpect(content().string(containsString("Time Left:")))
                .andExpect(content().string(containsString("1 hr 30 min")));

        mockMvc.perform(post("/assignments/50/quiz/start")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.remainingSeconds").isNumber());

        QuizSubmission sub = new QuizSubmission();
        sub.setScore(0);
        sub.setMaxScore(5);
        when(quizService.submitQuiz(eq(quiz), eq(student), any(), eq(startedAt))).thenReturn(sub);

        mockMvc.perform(post("/assignments/50/quiz/submit")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/50"));

        verify(quizService).submitQuiz(eq(quiz), eq(student), any(), eq(startedAt));
    }

    @Test
    void teacherCanSetAndEditDeadlineAndClosingWindowAndClosedBlocksStudents() throws Exception {
        User teacher = makeUser(1L, "teacher@studyhub.com", Role.TEACHER);
        User student = makeUser(2L, "student@studyhub.com", Role.STUDENT);
        StudyClass sc = makeClass(100L, teacher, "K4M9P2");

        Assignment closedTask = new Assignment();
        closedTask.setId(20L);
        closedTask.setTitle("Closed Essay");
        closedTask.setDueDate(LocalDate.of(2026, 12, 11));
        closedTask.setDueTime(LocalTime.of(17, 0));
        closedTask.setCloseAt(LocalDateTime.now().minusMinutes(10));
        closedTask.setType(AssignmentType.TASK);
        closedTask.setStudyClass(sc);

        Assignment closedQuiz = new Assignment();
        closedQuiz.setId(50L);
        closedQuiz.setTitle("Closed Quiz");
        closedQuiz.setDueDate(LocalDate.of(2026, 12, 11));
        closedQuiz.setCloseAt(LocalDateTime.now().minusMinutes(10));
        closedQuiz.setType(AssignmentType.QUIZ);
        closedQuiz.setStudyClass(sc);

        when(userService.getByEmail("teacher@studyhub.com")).thenReturn(teacher);
        when(userService.getByEmail("student@studyhub.com")).thenReturn(student);
        when(studyClassService.findClassesForUser(teacher)).thenReturn(List.of(sc));
        when(studyClassService.findOwnedByTeacher(100L, teacher)).thenReturn(sc);
        when(assignmentService.findById(20L)).thenReturn(closedTask);
        when(assignmentService.findById(50L)).thenReturn(closedQuiz);
        when(taskStatusService.findByStudentAndAssignment(student, closedTask)).thenReturn(Optional.empty());
        when(quizService.getSubmission(closedQuiz, student)).thenReturn(Optional.empty());

        mockMvc.perform(post("/assignments/new")
                        .with(user("teacher@studyhub.com").roles("TEACHER"))
                        .with(csrf())
                        .param("classId", "100")
                        .param("title", "With Close Window")
                        .param("dueDate", "2026-12-11")
                        .param("dueTime", "17:00")
                        .param("closeDate", "2026-12-12")
                        .param("closeTime", "23:59"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments"));

        verify(assignmentService).save(argThat(a ->
                LocalTime.of(17, 0).equals(a.getDueTime())
                        && LocalDateTime.of(2026, 12, 12, 23, 59).equals(a.getCloseAt())), eq(teacher));

        mockMvc.perform(get("/assignments/20/edit").with(user("teacher@studyhub.com").roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(view().name("assignments-form"))
                .andExpect(content().string(containsString("Closing Date (optional)")))
                .andExpect(content().string(containsString("Due Time (optional)")));

        mockMvc.perform(post("/assignments/20/edit")
                        .with(user("teacher@studyhub.com").roles("TEACHER"))
                        .with(csrf())
                        .param("classId", "100")
                        .param("title", "Reopened Essay")
                        .param("dueDate", "2026-12-15")
                        .param("dueTime", "")
                        .param("closeDate", "")
                        .param("closeTime", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments"));

        verify(assignmentService).save(argThat(a ->
                "Reopened Essay".equals(a.getTitle())
                        && a.getDueTime() == null
                        && a.getCloseAt() == null), eq(null));

        // Reset closedTask closeAt for student check
        closedTask.setCloseAt(LocalDateTime.now().minusMinutes(10));
        mockMvc.perform(get("/assignments/20").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(view().name("assignments-detail"))
                .andExpect(content().string(containsString("Submissions are no longer accepted")))
                .andExpect(content().string(containsString("Closed")));

        mockMvc.perform(get("/assignments/50/quiz").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/50"))
                .andExpect(flash().attributeExists("error"));

        mockMvc.perform(post("/assignments/50/quiz/submit")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/50"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    void studentCanSubmitLinkOrBothFileAndLinkAndViewsShowThem() throws Exception {
        User teacher = makeUser(1L, "teacher@studyhub.com", Role.TEACHER);
        User student = makeUser(2L, "student@studyhub.com", Role.STUDENT);
        StudyClass sc = makeClass(100L, teacher, "K4M9P2");

        Assignment task = new Assignment();
        task.setId(20L);
        task.setTitle("Project Submission");
        task.setDueDate(LocalDate.of(2026, 12, 20));
        task.setType(AssignmentType.TASK);
        task.setStudyClass(sc);

        TaskStatus statusWithBoth = new TaskStatus(student, task, true);
        statusWithBoth.setId(301L);
        statusWithBoth.setOriginalFileName("report.pdf");
        statusWithBoth.setStoredFileName("uuid-report.pdf");
        statusWithBoth.setFileSize(2048L);
        statusWithBoth.setSubmissionLink("https://github.com/student/project");
        statusWithBoth.setSubmissionLinkText("GitHub Project Repo");
        statusWithBoth.setSubmissionNote("Repo and report");

        when(userService.getByEmail("teacher@studyhub.com")).thenReturn(teacher);
        when(userService.getByEmail("student@studyhub.com")).thenReturn(student);
        when(assignmentService.findById(20L)).thenReturn(task);
        when(taskStatusService.findByStudentAndAssignment(student, task)).thenReturn(Optional.of(statusWithBoth));
        when(studyClassService.getEnrolledStudents(sc)).thenReturn(List.of(student));
        when(assignmentService.getStudentProgress(task, List.of(student)))
                .thenReturn(List.of(new AssignmentService.StudentProgressRow(student, true, statusWithBoth)));

        // Link only with description (no file part)
        mockMvc.perform(post("/assignments/20/submit")
                        .param("link", "https://drive.google.com/file/d/xyz")
                        .param("linkDescription", "Shared Google Doc")
                        .param("note", "Shared doc")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/20"));

        verify(taskStatusService).submitFile(eq(student), eq(task), isNull(),
                eq("https://drive.google.com/file/d/xyz"), eq("Shared Google Doc"), eq("Shared doc"));

        // Both file and link
        MockMultipartFile file = new MockMultipartFile(
                "file", "report.pdf", "application/pdf", "%PDF-1.4\nbody".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/assignments/20/submit")
                        .file(file)
                        .param("link", "https://github.com/student/project")
                        .param("linkDescription", "GitHub Project Repo")
                        .param("note", "Repo and report")
                        .with(user("student@studyhub.com").roles("STUDENT"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/assignments/20"));

        verify(taskStatusService).submitFile(eq(student), eq(task), any(),
                eq("https://github.com/student/project"), eq("GitHub Project Repo"), eq("Repo and report"));

        // Student detail shows Attach Link modal + both file and link description
        mockMvc.perform(get("/assignments/20").with(user("student@studyhub.com").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(view().name("assignments-detail"))
                .andExpect(content().string(containsString("attach-link-modal")))
                .andExpect(content().string(containsString("Web address (required)")))
                .andExpect(content().string(containsString("GitHub Project Repo")))
                .andExpect(content().string(containsString("https://github.com/student/project")))
                .andExpect(content().string(containsString("Open Link")))
                .andExpect(content().string(containsString("Download File")));

        // Teacher detail table shows link description, Download, and Open Link
        mockMvc.perform(get("/assignments/20").with(user("teacher@studyhub.com").roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(view().name("assignments-detail"))
                .andExpect(content().string(containsString("GitHub Project Repo")))
                .andExpect(content().string(containsString("https://github.com/student/project")))
                .andExpect(content().string(containsString("Open Link")))
                .andExpect(content().string(containsString("Download")));
    }

    private User makeUser(Long id, String email, Role role) {
        User u = new User();
        u.setId(id);
        u.setName("User " + id);
        u.setEmail(email);
        u.setRole(role);
        return u;
    }

    private StudyClass makeClass(Long id, User teacher, String code) {
        StudyClass sc = new StudyClass();
        sc.setId(id);
        sc.setName("Algorithms");
        sc.setSection("CS 202");
        sc.setTeacher(teacher);
        sc.setJoinCode(code);
        return sc;
    }
}
