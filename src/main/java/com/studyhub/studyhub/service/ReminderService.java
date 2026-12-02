package com.studyhub.studyhub.service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.ClassEnrollment;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.AssignmentRepository;
import com.studyhub.studyhub.repository.ClassEnrollmentRepository;
import com.studyhub.studyhub.repository.TaskStatusRepository;
import com.studyhub.studyhub.repository.UserRepository;

@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    private final AssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final TaskStatusRepository taskStatusRepository;
    private final ClassEnrollmentRepository enrollmentRepository;
    private final JavaMailSender mailSender;
    private final String mailFrom;
    private final Set<String> sentToday = ConcurrentHashMap.newKeySet();
    private LocalDate lastRunDate;

    public ReminderService(AssignmentRepository assignmentRepository,
                           UserRepository userRepository,
                           TaskStatusRepository taskStatusRepository,
                           ClassEnrollmentRepository enrollmentRepository,
                           ObjectProvider<JavaMailSender> mailSenderProvider,
                           @Value("${spring.mail.username:}") String mailFrom) {
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.taskStatusRepository = taskStatusRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.mailFrom = mailFrom;
    }

    @Scheduled(cron = "0 0 8 * * *")   // every day at 8:00 AM
    public void sendReminders() {
        LocalDate today = LocalDate.now();
        if (!today.equals(lastRunDate)) {
            sentToday.clear();
            lastRunDate = today;
        }

        LocalDate tomorrow = today.plusDays(1);
        List<Assignment> dueTomorrow = assignmentRepository.findAllByOrderByDueDateAsc().stream()
                .filter(a -> tomorrow.equals(a.getDueDate()))
                .toList();
        if (dueTomorrow.isEmpty()) {
            return;
        }

        Set<String> completedKeys = new HashSet<>();
        for (TaskStatus ts : taskStatusRepository.findByAssignmentIn(dueTomorrow)) {
            if (ts.isDone()) {
                completedKeys.add(ts.getStudent().getId() + ":" + ts.getAssignment().getId());
            }
        }

        List<StudyClass> classes = dueTomorrow.stream()
                .map(Assignment::getStudyClass)
                .filter(c -> c != null)
                .distinct()
                .toList();
        java.util.Map<Long, List<User>> studentsByClass = new java.util.HashMap<>();
        if (!classes.isEmpty()) {
            for (ClassEnrollment ce : enrollmentRepository.findByStudyClassIn(classes)) {
                studentsByClass.computeIfAbsent(ce.getStudyClass().getId(), id -> new java.util.ArrayList<>())
                        .add(ce.getStudent());
            }
        }
        List<User> allStudents = null;

        for (Assignment a : dueTomorrow) {
            List<User> recipients;
            if (a.getStudyClass() != null) {
                recipients = studentsByClass.getOrDefault(a.getStudyClass().getId(), List.of());
            } else {
                if (allStudents == null) {
                    allStudents = userRepository.findByRole(Role.STUDENT);
                }
                recipients = allStudents;
            }

            for (User student : recipients) {
                String key = student.getId() + ":" + a.getId();
                if (completedKeys.contains(key) || !sentToday.add(key)) {
                    continue;
                }

                String subject = "StudyHub Reminder: " + a.getTitle() + " is due tomorrow";
                String body = "Hi " + student.getName() + ",\n\n"
                        + "Friendly reminder that \"" + a.getTitle() + "\" is due tomorrow (" + a.getDueDate() + ").\n"
                        + "Log in to StudyHub to view details and mark it done.";

                if (mailSender != null && mailFrom != null && !mailFrom.isBlank()) {
                    try {
                        SimpleMailMessage msg = new SimpleMailMessage();
                        msg.setFrom(mailFrom);
                        msg.setTo(student.getEmail());
                        msg.setSubject(subject);
                        msg.setText(body);
                        mailSender.send(msg);
                        continue;
                    } catch (Exception e) {
                        log.warn("Failed to send reminder email to {}: {}", student.getEmail(), e.getMessage());
                    }
                }
                log.info("Reminder queued (SMTP not configured) for {}: {} due {}",
                        student.getEmail(), a.getTitle(), a.getDueDate());
            }
        }
    }
}
