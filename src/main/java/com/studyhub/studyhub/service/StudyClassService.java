package com.studyhub.studyhub.service;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studyhub.studyhub.model.Announcement;
import com.studyhub.studyhub.model.Assignment;
import com.studyhub.studyhub.model.ClassEnrollment;
import com.studyhub.studyhub.model.Material;
import com.studyhub.studyhub.model.Role;
import com.studyhub.studyhub.model.StudyClass;
import com.studyhub.studyhub.model.TaskStatus;
import com.studyhub.studyhub.model.User;
import com.studyhub.studyhub.repository.AnnouncementRepository;
import com.studyhub.studyhub.repository.AssignmentRepository;
import com.studyhub.studyhub.repository.ClassEnrollmentRepository;
import com.studyhub.studyhub.repository.CommentRepository;
import com.studyhub.studyhub.repository.MaterialRepository;
import com.studyhub.studyhub.repository.StudyClassRepository;
import com.studyhub.studyhub.repository.TaskStatusRepository;

@Service
public class StudyClassService {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StudyClassRepository studyClassRepository;
    private final ClassEnrollmentRepository enrollmentRepository;
    private final AnnouncementRepository announcementRepository;
    private final CommentRepository commentRepository;
    private final AssignmentRepository assignmentRepository;
    private final TaskStatusRepository taskStatusRepository;
    private final MaterialRepository materialRepository;
    private final FileStorageService fileStorageService;
    private final QuizService quizService;

    public StudyClassService(StudyClassRepository studyClassRepository,
                             ClassEnrollmentRepository enrollmentRepository,
                             AnnouncementRepository announcementRepository,
                             CommentRepository commentRepository,
                             AssignmentRepository assignmentRepository,
                             TaskStatusRepository taskStatusRepository,
                             MaterialRepository materialRepository,
                             FileStorageService fileStorageService,
                             QuizService quizService) {
        this.studyClassRepository = studyClassRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.announcementRepository = announcementRepository;
        this.commentRepository = commentRepository;
        this.assignmentRepository = assignmentRepository;
        this.taskStatusRepository = taskStatusRepository;
        this.materialRepository = materialRepository;
        this.fileStorageService = fileStorageService;
        this.quizService = quizService;
    }

    public List<StudyClass> findClassesForUser(User user) {
        if (user.getRole() == Role.TEACHER) {
            return studyClassRepository.findByTeacherOrderByCreatedAtDesc(user);
        }
        return enrollmentRepository.findByStudentOrderByJoinedAtDesc(user).stream()
                .map(ClassEnrollment::getStudyClass)
                .toList();
    }

    public List<StudyClass> resolveAllowedClasses(User user, Long classId) {
        List<StudyClass> userClasses = findClassesForUser(user);
        if (classId == null) {
            return userClasses;
        }
        return userClasses.stream()
                .filter(c -> c.getId().equals(classId))
                .findFirst()
                .map(List::of)
                .orElseThrow(() -> new AccessDeniedException("You do not have access to this class."));
    }

    public StudyClass findById(Long id) {
        return studyClassRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Class not found: " + id));
    }

    public StudyClass findByIdForUser(Long id, User user) {
        StudyClass sc = findById(id);
        verifyAccess(sc, user);
        return sc;
    }

    public StudyClass findOwnedByTeacher(Long id, User teacher) {
        StudyClass sc = findById(id);
        if (teacher.getRole() != Role.TEACHER || !sc.getTeacher().getId().equals(teacher.getId())) {
            throw new AccessDeniedException("You do not manage this class.");
        }
        return sc;
    }

    public void verifyAccess(StudyClass sc, User user) {
        if (sc == null) {
            if (user.getRole() == Role.TEACHER) {
                return;
            }
            throw new AccessDeniedException("This item is not assigned to any class.");
        }
        if (user.getRole() == Role.TEACHER) {
            if (!sc.getTeacher().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not manage this class.");
            }
            return;
        }
        if (!enrollmentRepository.existsByStudyClassAndStudent(sc, user)) {
            throw new AccessDeniedException("Join this class with its class code to view its content.");
        }
    }

    @Transactional
    public StudyClass createClass(User teacher, String name, String section, String description) {
        if (teacher.getRole() != Role.TEACHER) {
            throw new AccessDeniedException("Only teachers can create classes.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Class name is required.");
        }
        String trimmedName = name.trim();
        if (trimmedName.length() > 120) {
            throw new IllegalArgumentException("Class name must be 120 characters or fewer.");
        }
        String trimmedSection = (section == null || section.isBlank()) ? null : section.trim();
        if (trimmedSection != null && trimmedSection.length() > 60) {
            throw new IllegalArgumentException("Section must be 60 characters or fewer.");
        }
        String trimmedDesc = (description == null || description.isBlank()) ? null : description.trim();
        if (trimmedDesc != null && trimmedDesc.length() > 500) {
            throw new IllegalArgumentException("Description must be 500 characters or fewer.");
        }

        StudyClass sc = new StudyClass();
        sc.setName(trimmedName);
        sc.setSection(trimmedSection);
        sc.setDescription(trimmedDesc);
        sc.setTeacher(teacher);
        sc.setJoinCode(generateUniqueCode());
        return studyClassRepository.save(sc);
    }

    @Transactional
    public StudyClass regenerateJoinCode(Long classId, User teacher) {
        StudyClass sc = findOwnedByTeacher(classId, teacher);
        sc.setJoinCode(generateUniqueCode());
        return studyClassRepository.save(sc);
    }

    @Transactional
    public StudyClass joinByCode(User student, String rawCode) {
        if (student.getRole() != Role.STUDENT) {
            throw new AccessDeniedException("Only students join classes with a class code.");
        }
        if (rawCode == null || rawCode.isBlank()) {
            throw new IllegalArgumentException("Please enter a class code.");
        }
        String normalized = rawCode.trim().toUpperCase(Locale.ROOT);
        StudyClass sc = studyClassRepository.findByJoinCodeIgnoreCase(normalized)
                .orElseThrow(() -> new IllegalArgumentException("No class found with code \"" + normalized + "\"."));

        if (enrollmentRepository.existsByStudyClassAndStudent(sc, student)) {
            throw new IllegalArgumentException("You are already enrolled in " + sc.getDisplayLabel() + ".");
        }

        enrollmentRepository.save(new ClassEnrollment(sc, student));
        return sc;
    }

    @Transactional
    public void leaveClass(User student, Long classId) {
        StudyClass sc = findById(classId);
        ClassEnrollment enrollment = enrollmentRepository.findByStudyClassAndStudent(sc, student)
                .orElseThrow(() -> new IllegalArgumentException("You are not enrolled in this class."));

        List<Assignment> assignments = assignmentRepository.findByStudyClassInOrderByDueDateAsc(List.of(sc));
        if (!assignments.isEmpty()) {
            taskStatusRepository.deleteByStudentAndAssignmentIn(student, assignments);
        }
        enrollmentRepository.delete(enrollment);
    }

    public List<User> getEnrolledStudents(StudyClass studyClass) {
        return enrollmentRepository.findByStudyClassOrderByJoinedAtDesc(studyClass).stream()
                .map(ClassEnrollment::getStudent)
                .toList();
    }

    public Map<Long, Long> countStudentsByClasses(List<StudyClass> classes) {
        Map<Long, Long> counts = new HashMap<>();
        if (classes == null || classes.isEmpty()) {
            return counts;
        }
        for (Object[] row : enrollmentRepository.countStudentsByClassIn(classes)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    public long countUniqueStudents(List<StudyClass> classes) {
        if (classes == null || classes.isEmpty()) {
            return 0;
        }
        Set<Long> studentIds = new HashSet<>();
        for (ClassEnrollment ce : enrollmentRepository.findByStudyClassIn(classes)) {
            studentIds.add(ce.getStudent().getId());
        }
        return studentIds.size();
    }

    @Transactional
    public void deleteClass(Long classId, User teacher) {
        StudyClass sc = findOwnedByTeacher(classId, teacher);
        List<StudyClass> single = List.of(sc);

        List<Announcement> announcements = announcementRepository.findByStudyClassInOrderByPinnedDescPostedAtDesc(single);
        if (!announcements.isEmpty()) {
            commentRepository.clearParentLinksByAnnouncementIn(announcements);
            commentRepository.deleteByAnnouncementIn(announcements);
            announcementRepository.deleteAll(announcements);
        }

        List<Assignment> assignments = assignmentRepository.findByStudyClassInOrderByDueDateAsc(single);
        if (!assignments.isEmpty()) {
            for (Assignment a : assignments) {
                for (TaskStatus ts : taskStatusRepository.findByAssignment(a)) {
                    if (ts.hasFile()) {
                        fileStorageService.delete(ts.getStoredFileName());
                    }
                }
            }
            quizService.deleteQuizDataForAssignments(assignments);
            taskStatusRepository.deleteByAssignmentIn(assignments);
            assignmentRepository.deleteAll(assignments);
        }

        List<Material> materials = materialRepository.findByStudyClassInOrderByUploadedAtDesc(single);
        for (Material m : materials) {
            fileStorageService.delete(m.getStoredFileName());
        }
        if (!materials.isEmpty()) {
            materialRepository.deleteAll(materials);
        }

        enrollmentRepository.deleteByStudyClass(sc);
        studyClassRepository.delete(sc);
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 25; attempt++) {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            }
            String candidate = sb.toString();
            if (!studyClassRepository.existsByJoinCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique class code.");
    }
}
