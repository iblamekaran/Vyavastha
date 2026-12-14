package service;

import dao.ExamDAO;
import dao.StudentDAO;
import dao.SubjectConfigDAO;
import exception.ValidationException;
import model.Exam;
import model.Student;
import model.SubjectConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public class SubjectConfigService {
    private final SubjectConfigDAO dao = new SubjectConfigDAO();
    private final StudentDAO studentDAO = new StudentDAO();
    private final ExamDAO examDAO = new ExamDAO();

    public void save(String subjectCode, String subjectName, int hours, int minutes) {
        if (subjectCode == null || subjectCode.isBlank()) {
            throw new ValidationException("Subject code cannot be empty");
        }
        if (hours < 0 || hours > 12 || minutes < 0 || minutes >= 60) {
            throw new ValidationException("Hours must be 0-12 and minutes must be 0-59");
        }
        int totalMinutes = hours * 60 + minutes;
        if (totalMinutes < 15 || totalMinutes > 720) {
            throw new ValidationException("Duration must be between 15 minutes and 12 hours");
        }
        dao.upsert(new SubjectConfig(subjectCode.trim().toUpperCase(), subjectName, totalMinutes));
    }

    public int getDurationMinutes(String subjectCode) {
        if (subjectCode == null || subjectCode.isBlank()) return 180;
        return dao.findByCode(subjectCode).map(SubjectConfig::getDurationMinutes).orElse(180);
    }

    public List<SubjectConfig> list() {
        return dao.findAll();
    }

    public List<String> getAllKnownSubjectCodes() {
        Set<String> codes = new TreeSet<>();
        for (SubjectConfig cfg : dao.findAll()) codes.add(cfg.getSubjectCode());
        for (Student s : studentDAO.findAll()) codes.addAll(s.getEnrolledSubjects());
        for (Exam e : examDAO.findAll()) {
            if (!e.getSubjectCode().isEmpty()) codes.add(e.getSubjectCode());
        }
        return new ArrayList<>(codes);
    }

    public void delete(String subjectCode) {
        dao.delete(subjectCode);
    }
}
