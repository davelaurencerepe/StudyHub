package com.studyhub.studyhub;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.AssignmentType;
import com.studyhub.studyhub.model.ClassEnrollment;
import com.studyhub.studyhub.model.Comment;
import com.studyhub.studyhub.model.IntegrityEventType;
import com.studyhub.studyhub.model.QuestionType;
import com.studyhub.studyhub.model.QuizIntegrityEvent;
import com.studyhub.studyhub.model.QuizQuestion;
import com.studyhub.studyhub.model.QuizSubmission;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.AnnouncementRepository;
import com.studyhub.studyhub.repository.AssignmentRepository;
import com.studyhub.studyhub.repository.ClassEnrollmentRepository;
import com.studyhub.studyhub.repository.CommentRepository;
import com.studyhub.studyhub.repository.MaterialRepository;
import com.studyhub.studyhub.repository.QuizAnswerRepository;
import com.studyhub.studyhub.repository.QuizIntegrityEventRepository;
import com.studyhub.studyhub.repository.QuizQuestionRepository;
import com.studyhub.studyhub.repository.QuizSubmissionRepository;
import com.studyhub.studyhub.repository.StudyClassRepository;
import com.studyhub.studyhub.repository.TaskStatusRepository;
import com.studyhub.studyhub.repository.UserRepository;
import com.studyhub.studyhub.service.AnnouncementService;
import com.studyhub.studyhub.service.AssignmentService;
import com.studyhub.studyhub.service.CommentService;
import com.studyhub.studyhub.service.FileStorageService;
import com.studyhub.studyhub.service.QuizService;
import com.studyhub.studyhub.service.StudyClassService;
import com.studyhub.studyhub.service.TaskStatusService;
import com.studyhub.studyhub.service.UserService;
import com.studyhub.studyhub.util.TimeFormatUtil;

@ExtendWith(MockitoExtension.class)
class StudyhubServiceTests {

    @Mock private AssignmentRepository assignmentRepository;
    @Mock private TaskStatusRepository taskStatusRepository;
    @Mock private CommentRepository commentRepository;
    @Mock private AnnouncementService announcementService;
    @Mock private UserRepository userRepository;
    @Mock private StudyClassRepository studyClassRepository;
    @Mock private ClassEnrollmentRepository enrollmentRepository;
    @Mock private AnnouncementRepository announcementRepository;
    @Mock private MaterialRepository materialRepository;
    @Mock private FileStorageService mockFileStorageService;
    @Mock private QuizService mockQuizService;
    @Mock private QuizQuestionRepository quizQuestionRepository;
    @Mock private QuizSubmissionRepository quizSubmissionRepository;
    @Mock private QuizAnswerRepository quizAnswerRepository;
    @Mock private QuizIntegrityEventRepository quizIntegrityEventRepository;
    @Mock private TaskStatusService mockTaskStatusService;

    @Test
    void teacherCreatesClassWithJoinCodeAndStudentJoinsByCode() {
        User teacher = makeUser(1L, Role.TEACHER);
        User student = makeUser(2L, Role.STUDENT);

        when(studyClassRepository.existsByJoinCodeIgnoreCase(any())).thenReturn(false);
        when(studyClassRepository.save(any(StudyClass.class))).thenAnswer(inv -> {
            StudyClass sc = inv.getArgument(0);
            sc.setId(7L);
            return sc;
        });

        StudyClassService service = new StudyClassService(
                studyClassRepository, enrollmentRepository, announcementRepository,
                commentRepository, assignmentRepository, taskStatusRepository,
                materialRepository, mockFileStorageService, mockQuizService);

        StudyClass created = service.createClass(teacher, "Data Structures", "CS 201", "Stacks & Trees");
        assertNotNull(created.getJoinCode());
        assertEquals(6, created.getJoinCode().length());
        assertEquals(teacher, created.getTeacher());

        assertThrows(AccessDeniedException.class,
                () -> service.createClass(student, "Hack Class", null, null));

        when(studyClassRepository.findByJoinCodeIgnoreCase(created.getJoinCode())).thenReturn(Optional.of(created));
        when(enrollmentRepository.existsByStudyClassAndStudent(created, student)).thenReturn(false);

        StudyClass joined = service.joinByCode(student, "  " + created.getJoinCode().toLowerCase() + "  ");
        assertEquals(7L, joined.getId());
        verify(enrollmentRepository).save(any(ClassEnrollment.class));
    }

    @Test
    void studentAndTeacherFiltersWorkIncludingStudentPastDueTab() {
        Assignment upcoming = new Assignment();
        upcoming.setId(1L);
        upcoming.setTitle("Lab 1");
        upcoming.setDueDate(LocalDate.now().plusDays(2));

        Assignment overduePending = new Assignment();
        overduePending.setId(2L);
        overduePending.setTitle("Essay 1");
        overduePending.setDueDate(LocalDate.now().minusDays(2));

        Assignment completedOld = new Assignment();
        completedOld.setId(3L);
        completedOld.setTitle("Quiz 1");
        completedOld.setDueDate(LocalDate.now().minusDays(5));

        when(assignmentRepository.findAllByOrderByDueDateAsc())
                .thenReturn(List.of(completedOld, overduePending, upcoming));

        User student = makeUser(10L, Role.STUDENT);
        when(taskStatusRepository.findByStudent(student))
                .thenReturn(List.of(new TaskStatus(student, completedOld, true)));

        AssignmentService service = new AssignmentService(
                assignmentRepository, taskStatusRepository, mockFileStorageService, mockQuizService);

        assertEquals(1, service.findFiltered(student, "done", null).size());
        assertEquals(2, service.findFiltered(student, "pending", null).size());
        assertEquals(1, service.findFiltered(student, "overdue", null).size());
        assertEquals("Essay 1", service.findFiltered(student, "overdue", null).get(0).getAssignment().getTitle());

        User teacher = makeUser(20L, Role.TEACHER);
        assertEquals(1, service.findFiltered(teacher, "upcoming", null).size());
        assertEquals(2, service.findFiltered(teacher, "overdue", null).size());
        verify(taskStatusRepository, never()).findByStudent(teacher);
    }

    @Test
    void taskSubmissionRequiresFileAndUnsubmitRemovesIt(@TempDir Path tempDir) throws Exception {
        FileStorageService storage = new FileStorageService(tempDir.toString());
        TaskStatusService service = new TaskStatusService(taskStatusRepository, assignmentRepository, storage);

        User student = makeUser(3L, Role.STUDENT);
        Assignment task = new Assignment();
        task.setId(12L);
        task.setType(AssignmentType.TASK);

        when(taskStatusRepository.findByStudentAndAssignment(student, task)).thenReturn(Optional.empty());
        when(taskStatusRepository.save(any(TaskStatus.class))).thenAnswer(inv -> inv.getArgument(0));

        MockMultipartFile file = new MockMultipartFile(
                "file", "homework.pdf", "application/pdf",
                "%PDF-1.4\ncontent".getBytes(StandardCharsets.UTF_8));

        TaskStatus submitted = service.submitFile(student, task, file, "Done!");
        assertTrue(submitted.isDone());
        assertTrue(submitted.hasFile());
        assertEquals("homework.pdf", submitted.getOriginalFileName());
        assertEquals("Done!", submitted.getSubmissionNote());

        when(taskStatusRepository.findByStudentAndAssignment(student, task)).thenReturn(Optional.of(submitted));
        service.unsubmit(student, task);
        assertFalse(submitted.isDone());
        assertFalse(submitted.hasFile());
        assertNull(submitted.getSubmittedAt());
    }

    @Test
    void quizGradingAndTeacherIntegrityReportComputeScoresAndLogs() {
        QuizService quizService = new QuizService(
                quizQuestionRepository, quizSubmissionRepository, quizAnswerRepository,
                quizIntegrityEventRepository, mockTaskStatusService);

        Assignment quiz = new Assignment();
        quiz.setId(55L);
        quiz.setType(AssignmentType.QUIZ);

        User s1 = makeUser(1L, Role.STUDENT);
        User s2 = makeUser(2L, Role.STUDENT);

        QuizQuestion q1 = new QuizQuestion();
        q1.setId(101L);
        q1.setAssignment(quiz);
        q1.setQuestionOrder(1);
        q1.setPrompt("2 + 2 = ?");
        q1.setQuestionType(QuestionType.MULTIPLE_CHOICE);
        q1.setOptionA("3");
        q1.setOptionB("4");
        q1.setCorrectAnswer("B");
        q1.setPoints(2);

        QuizQuestion q2 = new QuizQuestion();
        q2.setId(102L);
        q2.setAssignment(quiz);
        q2.setQuestionOrder(2);
        q2.setPrompt("Capital of Japan?");
        q2.setQuestionType(QuestionType.SHORT_ANSWER);
        q2.setCorrectAnswer("Tokyo");
        q2.setPoints(2);

        QuizIntegrityEvent tabEv = new QuizIntegrityEvent(quiz, s1, IntegrityEventType.TAB_SWITCH, "New tab");
        QuizIntegrityEvent copyEv = new QuizIntegrityEvent(quiz, s1, IntegrityEventType.COPY_ATTEMPT, "Capital of Japan?");
        QuizIntegrityEvent blurEv = new QuizIntegrityEvent(quiz, s1, IntegrityEventType.WINDOW_COVERED, "Focus lost");

        when(quizSubmissionRepository.findByAssignmentAndStudent(quiz, s1)).thenReturn(Optional.empty());
        when(quizQuestionRepository.findByAssignmentOrderByQuestionOrderAsc(quiz)).thenReturn(List.of(q1, q2));
        when(quizIntegrityEventRepository.findByAssignmentAndStudentOrderByOccurredAtAsc(quiz, s1))
                .thenReturn(List.of(tabEv, copyEv, blurEv));
        when(quizSubmissionRepository.save(any(QuizSubmission.class))).thenAnswer(inv -> inv.getArgument(0));

        QuizSubmission sub1 = quizService.submitQuiz(
                quiz, s1, Map.of(101L, "B", 102L, "tokyo"), LocalDateTime.now().minusMinutes(5));

        assertEquals(4, sub1.getScore());
        assertEquals(4, sub1.getMaxScore());
        assertEquals(1, sub1.getTabSwitchCount());
        assertEquals(1, sub1.getWindowBlurCount());
        assertEquals(1, sub1.getCopyPasteCount());
        verify(mockTaskStatusService).markQuizDone(s1, quiz);

        QuizSubmission sub2 = new QuizSubmission();
        sub2.setStudent(s2);
        sub2.setScore(2);
        sub2.setMaxScore(4);

        when(quizSubmissionRepository.findByAssignmentOrderBySubmittedAtDesc(quiz)).thenReturn(List.of(sub1, sub2));
        when(quizIntegrityEventRepository.findByAssignmentOrderByOccurredAtDesc(quiz))
                .thenReturn(List.of(tabEv, copyEv, blurEv));

        QuizService.TeacherQuizReport report = quizService.getTeacherReport(quiz, List.of(s1, s2));
        assertEquals(4, report.maxScore());
        assertEquals(2, report.submittedCount());
        assertEquals(3.0, report.averageScore(), 0.01);
        assertEquals(75, report.averagePercent());
        QuizService.StudentQuizRow s1Row = report.rows().stream()
                .filter(r -> r.student().getId().equals(1L)).findFirst().orElseThrow();
        assertEquals(1, s1Row.tabSwitches());
        assertEquals(1, s1Row.windowCovered());
        assertEquals(1, s1Row.copyPasteAttempts());
        assertTrue(s1Row.copiedTexts().get(0).contains("Capital of Japan?"));
    }

    @Test
    void commentRepliesThreadCleanlyAndDeleteCascadesToReplies() {
        User student = makeUser(1L, Role.STUDENT);
        User otherStudent = makeUser(2L, Role.STUDENT);
        User teacher = makeUser(3L, Role.TEACHER);

        Announcement ann = new Announcement();
        ann.setId(100L);

        Comment parent = new Comment();
        parent.setId(50L);
        parent.setAuthor(student);
        parent.setAnnouncement(ann);
        parent.setText("Question");

        Comment reply = new Comment();
        reply.setId(51L);
        reply.setAuthor(teacher);
        reply.setAnnouncement(ann);
        reply.setParentComment(parent);
        reply.setText("Answer");

        when(announcementService.findById(100L)).thenReturn(ann);
        when(commentRepository.findById(50L)).thenReturn(Optional.of(parent));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(commentRepository.findByAnnouncementInOrderByCreatedAtAsc(List.of(ann)))
                .thenReturn(List.of(parent, reply));
        when(commentRepository.findByAnnouncementOrderByCreatedAtAsc(ann))
                .thenReturn(List.of(parent, reply));

        CommentService service = new CommentService(commentRepository, announcementService);

        Comment savedReply = service.add(100L, "  Here is the answer  ", teacher, 50L);
        assertEquals(parent, savedReply.getParentComment());
        assertEquals("Here is the answer", savedReply.getText());

        Map<Long, List<CommentService.CommentThread>> threads =
                service.findThreadsByAnnouncements(List.of(ann));
        assertEquals(1, threads.get(100L).size());
        assertEquals(1, threads.get(100L).get(0).replies().size());
        assertEquals("Answer", threads.get(100L).get(0).replies().get(0).comment().getText());

        assertThrows(AccessDeniedException.class, () -> service.delete(50L, otherStudent));
        verify(commentRepository, never()).deleteAll(any());

        service.delete(50L, student);
        verify(commentRepository).deleteAll(List.of(reply, parent));
    }

    @Test
    void fileStorageValidatesSignatureAndExtension(@TempDir Path tempDir) throws Exception {
        FileStorageService storage = new FileStorageService(tempDir.toString());

        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "notes.pdf", "application/pdf",
                "%PDF-1.4\nhello".getBytes(StandardCharsets.UTF_8));
        String stored = storage.store(validPdf);
        assertTrue(stored.endsWith(".pdf"));
        assertTrue(storage.load(stored).exists());

        MockMultipartFile spoofedPdf = new MockMultipartFile(
                "file", "evil.pdf", "application/pdf",
                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> storage.store(spoofedPdf));

        MockMultipartFile badExt = new MockMultipartFile(
                "file", "script.exe", "application/octet-stream",
                new byte[] {0x4D, 0x5A, 0x00, 0x00});
        assertThrows(IllegalArgumentException.class, () -> storage.store(badExt));
    }

    @Test
    void userServiceUpdatesNameAndChangesPassword() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        UserService userService = new UserService(userRepository, encoder);

        User user = makeUser(5L, Role.STUDENT);
        user.setPassword(encoder.encode("secret123"));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.updateName(user, "  Updated Name  ");
        assertEquals("Updated Name", user.getName());

        assertThrows(IllegalArgumentException.class,
                () -> userService.changePassword(user, "wrongpass", "newpass123"));

        userService.changePassword(user, "secret123", "newpass123");
        assertTrue(encoder.matches("newpass123", user.getPassword()));
    }

    @Test
    void timeFormatUtilFormatsRelativeWordsWith12HourClock() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 3, 21, 50);

        assertEquals("Today at 9:15 PM",
                TimeFormatUtil.formatRelative(LocalDateTime.of(2026, 12, 3, 21, 15), now));
        assertEquals("Yesterday at 8:05 AM",
                TimeFormatUtil.formatRelative(LocalDateTime.of(2026, 12, 2, 8, 5), now));
        assertEquals("3 days ago at 2:30 PM",
                TimeFormatUtil.formatRelative(LocalDateTime.of(2026, 11, 30, 14, 30), now));
        assertEquals("A week ago at 11:00 AM",
                TimeFormatUtil.formatRelative(LocalDateTime.of(2026, 11, 26, 11, 0), now));
        assertEquals("2 weeks ago at 4:45 PM",
                TimeFormatUtil.formatRelative(LocalDateTime.of(2026, 11, 19, 16, 45), now));
    }

    @Test
    void quizStartTimestampPersistsOnceAndPartialTimeoutAnswersAreSaved(@TempDir Path tempDir) throws Exception {
        FileStorageService storage = new FileStorageService(tempDir.toString());
        TaskStatusService statusService = new TaskStatusService(taskStatusRepository, assignmentRepository, storage);

        User student = makeUser(4L, Role.STUDENT);
        Assignment quiz = new Assignment();
        quiz.setId(77L);
        quiz.setType(AssignmentType.QUIZ);
        quiz.setTimeLimitMinutes(10);

        when(taskStatusRepository.findByStudentAndAssignment(student, quiz)).thenReturn(Optional.empty());
        when(taskStatusRepository.save(any(TaskStatus.class))).thenAnswer(inv -> inv.getArgument(0));

        LocalDateTime firstStart = statusService.startOrGetQuizStart(student, quiz);
        assertNotNull(firstStart);

        TaskStatus existing = new TaskStatus(student, quiz, false);
        existing.setQuizStartedAt(firstStart);
        when(taskStatusRepository.findByStudentAndAssignment(student, quiz)).thenReturn(Optional.of(existing));

        assertEquals(firstStart, statusService.startOrGetQuizStart(student, quiz));
        assertEquals(Optional.of(firstStart), statusService.getQuizStartedAt(student, quiz));

        QuizService quizService = new QuizService(
                quizQuestionRepository, quizSubmissionRepository, quizAnswerRepository,
                quizIntegrityEventRepository, mockTaskStatusService);

        QuizQuestion q1 = new QuizQuestion();
        q1.setId(201L);
        q1.setAssignment(quiz);
        q1.setQuestionOrder(1);
        q1.setPrompt("Answered question");
        q1.setQuestionType(QuestionType.SHORT_ANSWER);
        q1.setCorrectAnswer("Yes");
        q1.setPoints(3);

        QuizQuestion q2 = new QuizQuestion();
        q2.setId(202L);
        q2.setAssignment(quiz);
        q2.setQuestionOrder(2);
        q2.setPrompt("Unanswered on timeout");
        q2.setQuestionType(QuestionType.SHORT_ANSWER);
        q2.setCorrectAnswer("No");
        q2.setPoints(3);

        when(quizSubmissionRepository.findByAssignmentAndStudent(quiz, student)).thenReturn(Optional.empty());
        when(quizQuestionRepository.findByAssignmentOrderByQuestionOrderAsc(quiz)).thenReturn(List.of(q1, q2));
        when(quizIntegrityEventRepository.findByAssignmentAndStudentOrderByOccurredAtAsc(quiz, student))
                .thenReturn(List.of());
        when(quizSubmissionRepository.save(any(QuizSubmission.class))).thenAnswer(inv -> inv.getArgument(0));

        QuizSubmission partial = quizService.submitQuiz(quiz, student, Map.of(201L, "Yes"), firstStart);
        assertEquals(3, partial.getScore());
        assertEquals(6, partial.getMaxScore());
        verify(mockTaskStatusService).markQuizDone(student, quiz);
    }

    @Test
    void quizHoursAndMinutesResolveAndFormatCleanly() {
        assertNull(Assignment.resolveTimeLimitMinutes(null, null));
        assertEquals(90, Assignment.resolveTimeLimitMinutes(1, 30));
        assertEquals(120, Assignment.resolveTimeLimitMinutes(2, null));
        assertEquals(45, Assignment.resolveTimeLimitMinutes(null, 45));
        assertThrows(IllegalArgumentException.class, () -> Assignment.resolveTimeLimitMinutes(0, 0));
        assertThrows(IllegalArgumentException.class, () -> Assignment.resolveTimeLimitMinutes(1, 60));
        assertThrows(IllegalArgumentException.class, () -> Assignment.resolveTimeLimitMinutes(24, 1));

        Assignment quiz = new Assignment();
        quiz.setTimeLimitMinutes(90);
        assertEquals(1, quiz.getTimeLimitHoursPart());
        assertEquals(30, quiz.getTimeLimitMinutesPart());
        assertEquals("1 hr 30 min", quiz.getFormattedTimeLimit());

        quiz.setTimeLimitMinutes(120);
        assertEquals("2 hrs", quiz.getFormattedTimeLimit());

        quiz.setTimeLimitMinutes(45);
        assertEquals("45 min", quiz.getFormattedTimeLimit());
    }

    @Test
    void closeDateAndTimeResolveValidateAndBlockClosedSubmissions(@TempDir Path tempDir) throws Exception {
        LocalDate dueDate = LocalDate.of(2026, 12, 11);
        assertNull(Assignment.resolveCloseAt(dueDate, null, null, null));
        assertEquals(LocalDateTime.of(2026, 12, 12, 23, 59),
                Assignment.resolveCloseAt(dueDate, null, LocalDate.of(2026, 12, 12), null));
        assertEquals(LocalDateTime.of(2026, 12, 11, 17, 0),
                Assignment.resolveCloseAt(dueDate, LocalTime.of(14, 0), null, LocalTime.of(17, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> Assignment.resolveCloseAt(dueDate, LocalTime.of(17, 0), dueDate, LocalTime.of(16, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> Assignment.resolveCloseAt(dueDate, null, LocalDate.of(2026, 12, 10), null));

        FileStorageService storage = new FileStorageService(tempDir.toString());
        TaskStatusService statusService = new TaskStatusService(taskStatusRepository, assignmentRepository, storage);
        User student = makeUser(6L, Role.STUDENT);

        Assignment closedTask = new Assignment();
        closedTask.setId(88L);
        closedTask.setType(AssignmentType.TASK);
        closedTask.setDueDate(dueDate);
        closedTask.setCloseAt(LocalDateTime.now().minusMinutes(5));
        assertTrue(closedTask.isClosed());

        MockMultipartFile file = new MockMultipartFile(
                "file", "late.pdf", "application/pdf", "%PDF-1.4\nlate".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class,
                () -> statusService.submitFile(student, closedTask, file, null));
        assertThrows(IllegalArgumentException.class,
                () -> statusService.unsubmit(student, closedTask));
    }

    @Test
    void studentCanSubmitLinkOnlyFileAndLinkTogetherAndUnsubmitClearsBoth(@TempDir Path tempDir) throws Exception {
        FileStorageService storage = new FileStorageService(tempDir.toString());
        TaskStatusService statusService = new TaskStatusService(taskStatusRepository, assignmentRepository, storage);

        User student = makeUser(7L, Role.STUDENT);
        Assignment task = new Assignment();
        task.setId(91L);
        task.setType(AssignmentType.TASK);
        task.setDueDate(LocalDate.of(2026, 12, 20));

        when(taskStatusRepository.findByStudentAndAssignment(student, task)).thenReturn(Optional.empty());
        when(taskStatusRepository.save(any(TaskStatus.class))).thenAnswer(inv -> inv.getArgument(0));

        // Link only (auto-prepends https:// when scheme omitted)
        TaskStatus linkOnly = statusService.submitFile(student, task, null, "drive.google.com/file/d/abc", "Drive link");
        assertTrue(linkOnly.isDone());
        assertFalse(linkOnly.hasFile());
        assertTrue(linkOnly.hasLink());
        assertEquals("https://drive.google.com/file/d/abc", linkOnly.getSubmissionLink());
        assertEquals("Drive link", linkOnly.getSubmissionNote());

        // Validation guards
        assertThrows(IllegalArgumentException.class,
                () -> statusService.submitFile(student, task, null, "javascript:alert(1)", null));
        assertThrows(IllegalArgumentException.class,
                () -> statusService.submitFile(student, task, null, "   ", null));

        // Both file and link with description together
        when(taskStatusRepository.findByStudentAndAssignment(student, task)).thenReturn(Optional.of(linkOnly));
        MockMultipartFile file = new MockMultipartFile(
                "file", "slides.pdf", "application/pdf", "%PDF-1.4\nslides".getBytes(StandardCharsets.UTF_8));
        TaskStatus both = statusService.submitFile(student, task, file,
                "https://github.com/studyhub/demo", "Demo GitHub Repository", "Both attached");
        assertTrue(both.isDone());
        assertTrue(both.hasFile());
        assertTrue(both.hasLink());
        assertEquals("slides.pdf", both.getOriginalFileName());
        assertEquals("https://github.com/studyhub/demo", both.getSubmissionLink());
        assertEquals("Demo GitHub Repository", both.getSubmissionLinkText());
        assertEquals("Demo GitHub Repository", both.getDisplayLinkText());

        // Unsubmit clears file, link, and link description
        statusService.unsubmit(student, task);
        assertFalse(both.isDone());
        assertFalse(both.hasFile());
        assertFalse(both.hasLink());
        assertNull(both.getSubmissionLink());
        assertNull(both.getSubmissionLinkText());
    }

    private User makeUser(Long id, Role role) {
        User u = new User();
        u.setId(id);
        u.setName("User " + id);
        u.setEmail("user" + id + "@studyhub.com");
        u.setRole(role);
        return u;
    }
}
