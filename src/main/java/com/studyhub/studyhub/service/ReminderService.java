package com.studyhub.studyhub.service;

import java.time.LocalDate;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.AssignmentRepository;
import com.studyhub.studyhub.repository.TaskStatusRepository;
import com.studyhub.studyhub.repository.UserRepository;

@Service
public class ReminderService {

    private final AssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final TaskStatusRepository taskStatusRepository;
    private final JavaMailSender mailSender;
    private final String mailFrom;

    public ReminderService(AssignmentRepository assignmentRepository,
                           UserRepository userRepository,
                           TaskStatusRepository taskStatusRepository,
                           ObjectProvider<JavaMailSender> mailSenderProvider,
                           @Value("${spring.mail.username:}") String mailFrom) {
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.taskStatusRepository = taskStatusRepository;
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.mailFrom = mailFrom;
    }

    @Scheduled(cron = "0 0 8 * * *")   // every day at 8:00 AM
    public void sendReminders() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        for (Assignment a : assignmentRepository.findAllByOrderByDueDateAsc()) {
            if (!tomorrow.equals(a.getDueDate())) continue;

            for (User student : userRepository.findByRole(Role.STUDENT)) {
                boolean done = taskStatusRepository
                        .findByStudentAndAssignment(student, a)
                        .map(ts -> ts.isDone())
                        .orElse(false);
                if (done) continue;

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
                        System.err.println("Failed to send email to " + student.getEmail() + ": " + e.getMessage());
                    }
                }
                System.out.println("Reminder for " + student.getEmail() + ": "
                        + a.getTitle() + " is due tomorrow (" + a.getDueDate() + ")");
            }
        }
    }
}
