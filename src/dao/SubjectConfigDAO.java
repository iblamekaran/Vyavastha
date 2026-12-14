package dao;

import database.DBConnection;
import exception.DatabaseException;
import model.SubjectConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SubjectConfigDAO {
    public void upsert(SubjectConfig config) {
        String sql = "INSERT INTO subject_config (subject_code, subject_name, duration_minutes) VALUES (?,?,?) "
            + "ON DUPLICATE KEY UPDATE subject_name = VALUES(subject_name), duration_minutes = VALUES(duration_minutes)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, config.getSubjectCode());
            ps.setString(2, config.getSubjectName());
            ps.setInt(3, config.getDurationMinutes());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Could not save subject duration: " + e.getMessage(), e);
        }
    }

    public void ensureExists(String subjectCode, int defaultDurationMinutes) {
        String code = subjectCode == null ? "" : subjectCode.trim().toUpperCase();
        if (code.isEmpty()) return;
        String sql = "INSERT IGNORE INTO subject_config (subject_code, subject_name, duration_minutes) VALUES (?, '', ?)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, code);
            ps.setInt(2, defaultDurationMinutes);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Could not initialize subject config: " + e.getMessage(), e);
        }
    }

    public Optional<SubjectConfig> findByCode(String subjectCode) {
        String code = subjectCode == null ? "" : subjectCode.trim().toUpperCase();
        String sql = "SELECT subject_code, subject_name, duration_minutes FROM subject_config WHERE subject_code = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new SubjectConfig(
                        rs.getString("subject_code"),
                        rs.getString("subject_name"),
                        rs.getInt("duration_minutes")
                    ));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load subject config: " + e.getMessage(), e);
        }
        return Optional.empty();
    }

    public List<SubjectConfig> findAll() {
        List<SubjectConfig> list = new ArrayList<>();
        String sql = "SELECT subject_code, subject_name, duration_minutes FROM subject_config ORDER BY subject_code";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new SubjectConfig(
                    rs.getString("subject_code"),
                    rs.getString("subject_name"),
                    rs.getInt("duration_minutes")
                ));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load subject durations: " + e.getMessage(), e);
        }
        return list;
    }

    public void delete(String subjectCode) {
        String code = subjectCode == null ? "" : subjectCode.trim().toUpperCase();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM subject_config WHERE subject_code = ?")) {
            ps.setString(1, code);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Could not delete subject config: " + e.getMessage(), e);
        }
    }
}
