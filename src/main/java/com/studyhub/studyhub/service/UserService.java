package com.studyhub.studyhub.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean emailExists(String email) {
        return userRepository.existsByEmail(email);
    }

    /** Public registration helper with role support (defaults to STUDENT if role is null). */
    public User registerUser(String name, String email, String rawPassword, Role role) {
        User user = new User();
        user.setName(name.trim());
        user.setEmail(email.trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(role != null ? role : Role.STUDENT);
        return userRepository.save(user);
    }

    public User registerStudent(String name, String email, String rawPassword) {
        return registerUser(name, email, rawPassword, Role.STUDENT);
    }

    public User getByEmail(String email) {
        return userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + email));
    }

    public long countStudents() {
        return userRepository.countByRole(Role.STUDENT);
    }
}