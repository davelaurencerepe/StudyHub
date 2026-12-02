package com.studyhub.studyhub.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.UserRepository;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedDefaultTeacher;
    private final String defaultTeacherEmail;
    private final String defaultTeacherPassword;

    public DataSeeder(UserRepository userRepository,
                      PasswordEncoder passwordEncoder,
                      @Value("${studyhub.seed-default-teacher:true}") boolean seedDefaultTeacher,
                      @Value("${studyhub.default-teacher.email:teacher@studyhub.com}") String defaultTeacherEmail,
                      @Value("${studyhub.default-teacher.password:teacher123}") String defaultTeacherPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedDefaultTeacher = seedDefaultTeacher;
        this.defaultTeacherEmail = defaultTeacherEmail;
        this.defaultTeacherPassword = defaultTeacherPassword;
    }

    @Override
    public void run(String... args) {
        if (!seedDefaultTeacher) {
            return;
        }
        if (userRepository.countByRole(Role.TEACHER) == 0 && !userRepository.existsByEmail(defaultTeacherEmail)) {
            User teacher = new User();
            teacher.setName("Default Teacher");
            teacher.setEmail(defaultTeacherEmail.trim().toLowerCase());
            teacher.setPassword(passwordEncoder.encode(defaultTeacherPassword));
            teacher.setRole(Role.TEACHER);
            userRepository.save(teacher);
            log.info("Seeded starter teacher account: {}", teacher.getEmail());
        }
    }
}