package dao;

import database.DBConnection;
import exception.DatabaseException;
import model.Student;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class StudentDAO {
    public void insert(Student s) {
        String sql = "INSERT INTO student (roll_no, name, subject_code) VALUES (?,?,?)";
        String enrollSql = "INSERT IGNORE INTO student_enrollment (roll_no, subject_code) VALUES (?,?)";
        String cfgSql = "INSERT IGNORE INTO subject_config (subject_code, subject_name, duration_minutes) VALUES (?, '', 180)";
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setInt(1, s.getRollNo());
                    ps.setString(2, s.getName());
                    ps.setString(3, s.getSubjectCode());
                    ps.executeUpdate();
                }
                Set<String> subjects = new LinkedHashSet<>(s.getEnrolledSubjects());
                if (!s.getSubjectCode().isEmpty()) subjects.add(s.getSubjectCode());
                try (PreparedStatement ps = c.prepareStatement(enrollSql);
                     PreparedStatement cfgPs = c.prepareStatement(cfgSql)) {
                    for (String sub : subjects) {
                        ps.setInt(1, s.getRollNo());
                        ps.setString(2, sub);
                        ps.addBatch();
                        cfgPs.setString(1, sub);
                        cfgPs.addBatch();
                    }
                    ps.executeBatch();
                    cfgPs.executeBatch();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not save student: " + e.getMessage(), e);
        }
    }

    public void replaceEnrollments(int rollNo, Collection<String> subjects) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String s : subjects) {
            if (s != null && !s.isBlank()) normalized.add(s.trim().toUpperCase());
        }
        if (normalized.isEmpty()) return;
        String primary = normalized.iterator().next();
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement("UPDATE student SET subject_code = ? WHERE roll_no = ?")) {
                    ps.setString(1, primary);
                    ps.setInt(2, rollNo);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM student_enrollment WHERE roll_no = ?")) {
                    ps.setInt(1, rollNo);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement("INSERT IGNORE INTO student_enrollment (roll_no, subject_code) VALUES (?,?)");
                     PreparedStatement cfgPs = c.prepareStatement("INSERT IGNORE INTO subject_config (subject_code, subject_name, duration_minutes) VALUES (?, '', 180)")) {
                    for (String sub : normalized) {
                        ps.setInt(1, rollNo);
                        ps.setString(2, sub);
                        ps.addBatch();
                        cfgPs.setString(1, sub);
                        cfgPs.addBatch();
                    }
                    ps.executeBatch();
                    cfgPs.executeBatch();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not update student enrollments: " + e.getMessage(), e);
        }
    }

    public void delete(int rollNo) {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM student WHERE roll_no = ?")) {
            ps.setInt(1, rollNo);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Could not delete student: " + e.getMessage(), e);
        }
    }

    public boolean exists(int rollNo) {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM student WHERE roll_no = ?")) {
            ps.setInt(1, rollNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not check student: " + e.getMessage(), e);
        }
    }

    public List<Student> findAll() {
        String sql = "SELECT s.roll_no, s.name, s.subject_code, se.subject_code AS enrolled_subject "
            + "FROM student s LEFT JOIN student_enrollment se ON s.roll_no = se.roll_no "
            + "ORDER BY s.roll_no, se.subject_code";
        Map<Integer, Student> map = new LinkedHashMap<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int rollNo = rs.getInt("roll_no");
                String name = rs.getString("name");
                String primary = rs.getString("subject_code");
                String enrolled = rs.getString("enrolled_subject");
                Student existing = map.get(rollNo);
                if (existing == null) {
                    List<String> list = new ArrayList<>();
                    String effectivePrimary;
                    if (enrolled != null && !enrolled.isBlank()) {
                        list.add(enrolled);
                        effectivePrimary = enrolled;
                    } else {
                        if (primary != null && !primary.isBlank()) list.add(primary);
                        effectivePrimary = primary;
                    }
                    existing = new Student(rollNo, name, effectivePrimary, list);
                    map.put(rollNo, existing);
                } else if (enrolled != null && !enrolled.isBlank()) {
                    Set<String> updated = new LinkedHashSet<>(existing.getEnrolledSubjects());
                    updated.add(enrolled);
                    existing.setEnrolledSubjects(updated);
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load students: " + e.getMessage(), e);
        }
        return new ArrayList<>(map.values());
    }

    public List<Student> findBySubject(String subjectCode) {
        if (subjectCode == null || subjectCode.isBlank()) return new ArrayList<>();
        return findBySubjects(Collections.singletonList(subjectCode.trim().toUpperCase()));
    }

    public List<Student> findBySubjects(Collection<String> subjects) {
        if (subjects == null || subjects.isEmpty()) return new ArrayList<>();
        Set<String> normalized = new LinkedHashSet<>();
        for (String sub : subjects) {
            if (sub != null && !sub.isBlank()) normalized.add(sub.trim().toUpperCase());
        }
        if (normalized.isEmpty()) return new ArrayList<>();

        Map<Integer, Student> allByRoll = new LinkedHashMap<>();
        for (Student s : findAll()) {
            allByRoll.put(s.getRollNo(), s);
        }

        List<Student> result = new ArrayList<>();
        for (Student s : allByRoll.values()) {
            for (String target : normalized) {
                if (s.hasSubject(target)) {
                    result.add(new Student(s.getRollNo(), s.getName(), target, s.getEnrolledSubjects()));
                }
            }
        }
        return result;
    }
}
