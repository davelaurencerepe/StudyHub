package com.studyhub.studyhub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class StudyhubApplication {

    public static void main(String[] args) {
        SpringApplication.run(StudyhubApplication.class, args);
        System.out.println("\n============================================================");
        System.out.println("  StudyHub is running successfully!");
        System.out.println("  Access in your browser: http://localhost:8081");
        System.out.println("============================================================\n");
    }
}