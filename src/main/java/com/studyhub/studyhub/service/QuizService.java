package com.studyhub.studyhub.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.IntegrityEventType;
import com.studyhub.studyhub.model.QuestionType;
import com.studyhub.studyhub.model.QuizAnswer;
import com.studyhub.studyhub.model.QuizIntegrityEvent;
import com.studyhub.studyhub.model.QuizQuestion;
import com.studyhub.studyhub.model.QuizSubmission;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.QuizAnswerRepository;
import com.studyhub.studyhub.repository.QuizIntegrityEventRepository;
import com.studyhub.studyhub.repository.QuizQuestionRepository;
import com.studyhub.studyhub.repository.QuizSubmissionRepository;

@Service
public class QuizService {

    public record QuestionInput(
            String prompt,
            QuestionType type,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String correctAnswer,
            int points) {}

    public record StudentQuizRow(
            User student,
            QuizSubmission submission,
            List<QuizIntegrityEvent> events,
            long tabSwitches,
            long windowCovered,
            long fullscreenExits,
            long copyPasteAttempts,
            List<String> copiedTexts) {

        public long getTotalFlags() {
            return tabSwitches + windowCovered + fullscreenExits + copyPasteAttempts;
        }
    }

    public record TeacherQuizReport(
            int totalQuestions,
            int maxScore,
            int submittedCount,
            int enrolledCount,
            double averageScore,
            int averagePercent,
            List<StudentQuizRow> rows) {}

    private final QuizQuestionRepository questionRepository;
    private final QuizSubmissionRepository submissionRepository;
    private final QuizAnswerRepository answerRepository;
    private final QuizIntegrityEventRepository eventRepository;
    private final TaskStatusService taskStatusService;

    public QuizService(QuizQuestionRepository questionRepository,
                       QuizSubmissionRepository submissionRepository,
                       QuizAnswerRepository answerRepository,
                       QuizIntegrityEventRepository eventRepository,
                       TaskStatusService taskStatusService) {
        this.questionRepository = questionRepository;
        this.submissionRepository = submissionRepository;
        this.answerRepository = answerRepository;
        this.eventRepository = eventRepository;
        this.taskStatusService = taskStatusService;
    }

    public List<QuizQuestion> getQuestions(Assignment assignment) {
        return questionRepository.findByAssignmentOrderByQuestionOrderAsc(assignment);
    }

    @Transactional
    public void saveQuizQuestions(Assignment assignment, List<QuestionInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("Please add at least one question to the quiz.");
        }

        List<QuizQuestion> existing = questionRepository.findByAssignmentOrderByQuestionOrderAsc(assignment);
        if (!existing.isEmpty()) {
            List<QuizSubmission> subs = submissionRepository.findByAssignmentOrderBySubmittedAtDesc(assignment);
            if (!subs.isEmpty()) {
                throw new IllegalArgumentException(
                        "Cannot replace questions after students have already submitted answers.");
            }
            questionRepository.deleteByAssignment(assignment);
        }

        List<QuizQuestion> toSave = new ArrayList<>();
        int order = 1;
        for (QuestionInput in : inputs) {
            if (in.prompt() == null || in.prompt().isBlank()) {
                throw new IllegalArgumentException("Every question must have a prompt.");
            }
            int pts = Math.max(1, in.points());
            QuizQuestion q = new QuizQuestion();
            q.setAssignment(assignment);
            q.setQuestionOrder(order++);
            q.setPrompt(in.prompt().trim());
            q.setPoints(pts);

            QuestionType qType = in.type() == null ? QuestionType.MULTIPLE_CHOICE : in.type();
            q.setQuestionType(qType);

            if (qType == QuestionType.MULTIPLE_CHOICE) {
                String a = trimOrNull(in.optionA());
                String b = trimOrNull(in.optionB());
                String c = trimOrNull(in.optionC());
                String d = trimOrNull(in.optionD());
                if (a == null || b == null) {
                    throw new IllegalArgumentException(
                            "Question " + q.getQuestionOrder() + " must have at least Options A and B.");
                }
                String correct = in.correctAnswer() == null ? "" : in.correctAnswer().trim().toUpperCase(Locale.ROOT);
                if (!List.of("A", "B", "C", "D").contains(correct)
                        || ("C".equals(correct) && c == null)
                        || ("D".equals(correct) && d == null)) {
                    throw new IllegalArgumentException(
                            "Question " + q.getQuestionOrder() + " has an invalid correct option.");
                }
                q.setOptionA(a);
                q.setOptionB(b);
                q.setOptionC(c);
                q.setOptionD(d);
                q.setCorrectAnswer(correct);
            } else {
                String expected = trimOrNull(in.correctAnswer());
                if (expected == null) {
                    throw new IllegalArgumentException(
                            "Question " + q.getQuestionOrder() + " requires an expected short answer.");
                }
                q.setCorrectAnswer(expected);
            }
            toSave.add(q);
        }

        questionRepository.saveAll(toSave);
    }

    public Optional<QuizSubmission> getSubmission(Assignment assignment, User student) {
        return submissionRepository.findByAssignmentAndStudent(assignment, student);
    }

    public List<QuizAnswer> getAnswers(QuizSubmission submission) {
        return answerRepository.findBySubmissionOrderByIdAsc(submission);
    }

    @Transactional
    public QuizIntegrityEvent logIntegrityEvent(Assignment assignment, User student,
                                                IntegrityEventType type, String detail) {
        String cleanDetail = null;
        if (detail != null && !detail.isBlank()) {
            String trimmed = detail.trim();
            cleanDetail = trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
        }
        return eventRepository.save(new QuizIntegrityEvent(assignment, student, type, cleanDetail));
    }

    @Transactional
    public QuizSubmission submitQuiz(Assignment assignment, User student,
                                     Map<Long, String> submittedAnswers, LocalDateTime startedAt) {
        if (submissionRepository.findByAssignmentAndStudent(assignment, student).isPresent()) {
            throw new IllegalArgumentException("You have already submitted this quiz.");
        }

        List<QuizQuestion> questions = getQuestions(assignment);
        if (questions.isEmpty()) {
            throw new IllegalArgumentException("This quiz has no questions yet.");
        }

        int score = 0;
        int maxScore = 0;
        List<QuizAnswer> answersToSave = new ArrayList<>();

        for (QuizQuestion q : questions) {
            maxScore += q.getPoints();
            String rawAns = submittedAnswers == null ? null : submittedAnswers.get(q.getId());
            String cleanAns = rawAns == null ? "" : rawAns.trim();

            boolean isCorrect;
            if (q.getQuestionType() == QuestionType.MULTIPLE_CHOICE) {
                isCorrect = !cleanAns.isEmpty() && cleanAns.equalsIgnoreCase(q.getCorrectAnswer());
            } else {
                isCorrect = !cleanAns.isEmpty() && cleanAns.equalsIgnoreCase(q.getCorrectAnswer().trim());
            }

            int earned = isCorrect ? q.getPoints() : 0;
            score += earned;

            QuizAnswer ans = new QuizAnswer();
            ans.setQuestion(q);
            ans.setStudentAnswer(cleanAns.length() > 1000 ? cleanAns.substring(0, 1000) : cleanAns);
            ans.setCorrect(isCorrect);
            ans.setPointsEarned(earned);
            answersToSave.add(ans);
        }

        List<QuizIntegrityEvent> events =
                eventRepository.findByAssignmentAndStudentOrderByOccurredAtAsc(assignment, student);

        int tabSwitches = 0;
        int windowBlurs = 0;
        int fullscreenExits = 0;
        int copyPastes = 0;
        for (QuizIntegrityEvent ev : events) {
            switch (ev.getEventType()) {
                case TAB_SWITCH -> tabSwitches++;
                case WINDOW_COVERED -> windowBlurs++;
                case FULLSCREEN_EXIT -> fullscreenExits++;
                case COPY_ATTEMPT, PASTE_ATTEMPT, CUT_ATTEMPT -> copyPastes++;
            }
        }

        QuizSubmission sub = new QuizSubmission();
        sub.setAssignment(assignment);
        sub.setStudent(student);
        sub.setScore(score);
        sub.setMaxScore(maxScore);
        sub.setStartedAt(startedAt != null ? startedAt : LocalDateTime.now());
        sub.setSubmittedAt(LocalDateTime.now());
        sub.setTabSwitchCount(tabSwitches);
        sub.setWindowBlurCount(windowBlurs);
        sub.setFullscreenExitCount(fullscreenExits);
        sub.setCopyPasteCount(copyPastes);

        QuizSubmission saved = submissionRepository.save(sub);
        for (QuizAnswer ans : answersToSave) {
            ans.setSubmission(saved);
        }
        answerRepository.saveAll(answersToSave);
        taskStatusService.markQuizDone(student, assignment);
        return saved;
    }

    public TeacherQuizReport getTeacherReport(Assignment assignment, List<User> enrolledStudents) {
        List<QuizQuestion> questions = getQuestions(assignment);
        int maxScore = questions.stream().mapToInt(QuizQuestion::getPoints).sum();

        List<QuizSubmission> submissions = submissionRepository.findByAssignmentOrderBySubmittedAtDesc(assignment);
        Map<Long, QuizSubmission> subByStudent = new HashMap<>();
        for (QuizSubmission s : submissions) {
            subByStudent.put(s.getStudent().getId(), s);
        }

        List<QuizIntegrityEvent> allEvents = eventRepository.findByAssignmentOrderByOccurredAtDesc(assignment);
        Map<Long, List<QuizIntegrityEvent>> eventsByStudent = new HashMap<>();
        for (QuizIntegrityEvent ev : allEvents) {
            eventsByStudent.computeIfAbsent(ev.getStudent().getId(), id -> new ArrayList<>()).add(ev);
        }

        List<StudentQuizRow> rows = enrolledStudents.stream()
                .sorted(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER))
                .map(student -> {
                    QuizSubmission sub = subByStudent.get(student.getId());
                    List<QuizIntegrityEvent> evs = eventsByStudent.getOrDefault(student.getId(), List.of());

                    long tabSwitches = evs.stream().filter(e -> e.getEventType() == IntegrityEventType.TAB_SWITCH).count();
                    long windowCovered = evs.stream().filter(e -> e.getEventType() == IntegrityEventType.WINDOW_COVERED).count();
                    long fsExits = evs.stream().filter(e -> e.getEventType() == IntegrityEventType.FULLSCREEN_EXIT).count();
                    long copyPastes = evs.stream().filter(e ->
                            e.getEventType() == IntegrityEventType.COPY_ATTEMPT
                                    || e.getEventType() == IntegrityEventType.PASTE_ATTEMPT
                                    || e.getEventType() == IntegrityEventType.CUT_ATTEMPT).count();

                    List<String> copiedTexts = evs.stream()
                            .filter(e -> (e.getEventType() == IntegrityEventType.COPY_ATTEMPT
                                    || e.getEventType() == IntegrityEventType.PASTE_ATTEMPT
                                    || e.getEventType() == IntegrityEventType.CUT_ATTEMPT)
                                    && e.getDetail() != null && !e.getDetail().isBlank())
                            .map(e -> e.getEventType().name().replace("_ATTEMPT", "") + ": \"" + e.getDetail() + "\"")
                            .toList();

                    return new StudentQuizRow(
                            student, sub, evs, tabSwitches, windowCovered, fsExits, copyPastes, copiedTexts);
                })
                .toList();

        int submittedCount = submissions.size();
        double avgScore = submittedCount == 0
                ? 0.0
                : submissions.stream().mapToInt(QuizSubmission::getScore).average().orElse(0.0);
        int avgPercent = (maxScore == 0 || submittedCount == 0)
                ? 0
                : (int) Math.round(avgScore * 100.0 / maxScore);

        return new TeacherQuizReport(
                questions.size(), maxScore, submittedCount, enrolledStudents.size(),
                avgScore, avgPercent, rows);
    }

    @Transactional
    public void deleteQuizData(Assignment assignment) {
        List<QuizSubmission> subs = submissionRepository.findByAssignmentOrderBySubmittedAtDesc(assignment);
        if (!subs.isEmpty()) {
            answerRepository.deleteBySubmissionIn(subs);
            submissionRepository.deleteByAssignment(assignment);
        }
        eventRepository.deleteByAssignment(assignment);
        questionRepository.deleteByAssignment(assignment);
    }

    @Transactional
    public void deleteQuizDataForAssignments(List<Assignment> assignments) {
        if (assignments == null || assignments.isEmpty()) return;
        List<QuizSubmission> subs = submissionRepository.findByAssignmentIn(assignments);
        if (!subs.isEmpty()) {
            answerRepository.deleteBySubmissionIn(subs);
            submissionRepository.deleteByAssignmentIn(assignments);
        }
        eventRepository.deleteByAssignmentIn(assignments);
        questionRepository.deleteByAssignmentIn(assignments);
    }

    private String trimOrNull(String val) {
        if (val == null || val.isBlank()) return null;
        return val.trim();
    }
}
