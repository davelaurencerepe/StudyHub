package com.studyhub.studyhub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.User;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    List<User> findByRole(Role role);   // used by the email reminders later
    long countByRole(Role role);
}