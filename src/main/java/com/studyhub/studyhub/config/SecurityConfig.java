package com.studyhub.studyhub.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/register", "/css/**", "/js/**", "/error").permitAll()
                // teacher-only pages and actions
                .requestMatchers(
                    "/classes/new", "/classes/*/regenerate-code", "/classes/*/delete",
                    "/announcements/new", "/announcements/*/edit", "/announcements/*/delete",
                    "/assignments/new", "/assignments/quiz/new", "/assignments/*/edit", "/assignments/*/delete",
                    "/materials/upload", "/materials/*/delete"
                ).hasRole("TEACHER")
                // student-only actions
                .requestMatchers(
                    "/classes/join", "/classes/*/leave",
                    "/tasks/*/toggle",
                    "/assignments/*/submit", "/assignments/*/unsubmit",
                    "/assignments/*/quiz", "/assignments/*/quiz/start",
                    "/assignments/*/quiz/proctor", "/assignments/*/quiz/submit"
                ).hasRole("STUDENT")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("email")
                .defaultSuccessUrl("/dashboard", true)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutSuccessUrl("/login?logout")
                .permitAll()
            );

        return http.build();
    }
}