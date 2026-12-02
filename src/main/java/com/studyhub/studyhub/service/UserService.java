package com.studyhub.studyhub.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    public List<User> findStudents() {
        return userRepository.findByRole(Role.STUDENT);
    }

    public long countStudents() {
        return userRepository.countByRole(Role.STUDENT);
    }

    @Transactional
    public User updateName(User user, String newName) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Name is required.");
        }
        String trimmed = newName.trim();
        if (trimmed.length() > 100) {
            throw new IllegalArgumentException("Name must be 100 characters or fewer.");
        }
        user.setName(trimmed);
        return userRepository.save(user);
    }

    @Transactional
    public void changePassword(User user, String currentPassword, String newPassword) {
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters.");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }
}