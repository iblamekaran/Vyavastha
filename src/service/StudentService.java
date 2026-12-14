package service;

import dao.ExamDAO;
import dao.StudentDAO;
import exception.ValidationException;
import model.Exam;
import model.ExamStatus;
import model.Student;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class StudentService {
    private final StudentDAO dao = new StudentDAO();
    private final ExamDAO examDAO = new ExamDAO();

    public void add(int rollNo, String name, String subject) {
        List<String> parsed = parseSubjects(subject);
        if (parsed.isEmpty()) throw new ValidationException("Subject cannot be empty");
        add(rollNo, name, parsed);
    }

    public void add(int rollNo, String name, Collection<String> subjects) {
        if (rollNo <= 0) throw new ValidationException("Roll number must be a positive number");
        if (name == null || name.isBlank()) throw new ValidationException("Name cannot be empty");
        Set<String> normalized = normalizeSubjects(subjects);
        if (normalized.isEmpty()) throw new ValidationException("At least one subject is required");
        if (dao.exists(rollNo)) throw new ValidationException("Roll number " + rollNo + " already exists");
        verifyNoApprovedExamOverlap(rollNo, normalized);
        String primary = normalized.iterator().next();
        dao.insert(new Student(rollNo, name.trim(), primary, normalized));
    }

    public void updateEnrollments(int rollNo, String subjectsText) {
        List<String> parsed = parseSubjects(subjectsText);
        if (parsed.isEmpty()) throw new ValidationException("Enter at least one subject code");
        if (!dao.exists(rollNo)) throw new ValidationException("Student with roll " + rollNo + " does not exist");
        verifyNoApprovedExamOverlap(rollNo, parsed);
        dao.replaceEnrollments(rollNo, parsed);
    }

    private void verifyNoApprovedExamOverlap(int rollNo, Collection<String> subjects) {
        Set<String> targetSubs = normalizeSubjects(subjects);
        List<Exam> approved = new ArrayList<>();
        for (Exam e : examDAO.findAll()) {
            if (e.getStatus() == ExamStatus.APPROVED && e.isScheduled() && targetSubs.contains(e.getSubjectCode())) {
                approved.add(e);
            }
        }
        for (int i = 0; i < approved.size(); i++) {
            for (int j = i + 1; j < approved.size(); j++) {
                Exam a = approved.get(i);
                Exam b = approved.get(j);
                if (a.overlapsWith(b)) {
                    throw new ValidationException("Cannot enroll student #" + rollNo + " in both "
                        + a.getSubjectCode() + " and " + b.getSubjectCode()
                        + ": APPROVED exams on " + a.getExamDate() + " overlap ("
                        + a.getFormattedTimeRange() + " vs " + b.getFormattedTimeRange()
                        + "). Reschedule or unapprove one exam first.");
                }
            }
        }
    }

    public static List<String> parseSubjects(String text) {
        if (text == null || text.isBlank()) return new ArrayList<>();
        Set<String> set = new LinkedHashSet<>();
        for (String token : text.split("[,;/\\s]+")) {
            String trimmed = token.trim().toUpperCase();
            if (!trimmed.isEmpty()) set.add(trimmed);
        }
        return new ArrayList<>(set);
    }

    private Set<String> normalizeSubjects(Collection<String> subjects) {
        Set<String> set = new LinkedHashSet<>();
        if (subjects != null) {
            for (String s : subjects) {
                if (s != null && !s.isBlank()) set.add(s.trim().toUpperCase());
            }
        }
        return set;
    }

    public void delete(int rollNo) {
        dao.delete(rollNo);
    }

    public List<Student> list() {
        return dao.findAll();
    }

    // Stream API implementation (Syllabus: filter, map, sorted, distinct, collect)
    public List<Student> filterBySubject(String subject) {
        return dao.findAll().stream()
            .filter(s -> s.hasSubject(subject))
            .sorted(Comparator.comparingInt(Student::getRollNo))
            .collect(Collectors.toList());
    }

    public List<String> getAllSubjectCodes() {
        return dao.findAll().stream()
            .flatMap(s -> s.getEnrolledSubjects().stream())
            .distinct()
            .sorted()
            .collect(Collectors.toList());
    }
}
