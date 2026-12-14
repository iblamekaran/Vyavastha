package dao;

import database.DBConnection;
import exception.AllocationException;
import exception.DatabaseException;
import model.Allocation;
import model.Exam;
import model.ExamStatus;
import model.Invigilator;
import model.Room;
import model.Seat;
import model.Student;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AllocationDAO {
    public void saveSession(LocalDate date, String slot, List<Allocation> allocations,
                            Map<Room, Invigilator> invigilators) {
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                clear(c, date, slot);
                String seatSql = "INSERT INTO allocation "
                    + "(exam_id, exam_date, slot, roll_no, room_id, row_no, col_no) VALUES (NULL,?,?,?,?,?,?)";
                try (PreparedStatement ps = c.prepareStatement(seatSql)) {
                    for (Allocation a : allocations) {
                        ps.setDate(1, Date.valueOf(date));
                        ps.setString(2, slot);
                        ps.setInt(3, a.getStudent().getRollNo());
                        ps.setInt(4, a.getSeat().getRoom().getRoomId());
                        ps.setInt(5, a.getSeat().getRow());
                        ps.setInt(6, a.getSeat().getCol());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                String invSql = "INSERT INTO invigilator_assignment "
                    + "(exam_id, exam_date, slot, room_id, invigilator_id) VALUES (NULL,?,?,?,?)";
                try (PreparedStatement ps = c.prepareStatement(invSql)) {
                    for (Map.Entry<Room, Invigilator> e : invigilators.entrySet()) {
                        ps.setDate(1, Date.valueOf(date));
                        ps.setString(2, slot);
                        ps.setInt(3, e.getKey().getRoomId());
                        ps.setInt(4, e.getValue().getInvigilatorId());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not save allocation (nothing was changed): "
                + e.getMessage(), e);
        }
    }

    public void saveExamAllocation(Exam exam, List<Room> assignedRooms,
                                   Map<Room, Invigilator> invigilators,
                                   List<Allocation> allocations) {
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                verifyNoDbOverlap(c, exam, assignedRooms, invigilators, Set.of(exam.getExamId()));
                saveExamAllocationInTx(c, exam, assignedRooms, invigilators, allocations);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException ignored) {}
                if (e instanceof RuntimeException) throw (RuntimeException) e;
                throw new DatabaseException("Could not save exam allocation (nothing was changed): "
                    + e.getMessage(), e);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not open transaction for exam allocation: " + e.getMessage(), e);
        }
    }

    public static void saveExamAllocationInTx(Connection c, Exam exam, List<Room> assignedRooms,
                                              Map<Room, Invigilator> invigilators,
                                              List<Allocation> allocations) throws SQLException {
        clearExamInTx(c, exam.getExamId());
        if (!exam.isScheduled()) return;

        if (assignedRooms != null && !assignedRooms.isEmpty()) {
            String eraSql = "INSERT INTO exam_room_assignment (exam_id, room_id, invigilator_id) VALUES (?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(eraSql)) {
                for (Room room : assignedRooms) {
                    Invigilator inv = invigilators == null ? null : invigilators.get(room);
                    ps.setInt(1, exam.getExamId());
                    ps.setInt(2, room.getRoomId());
                    if (inv != null) {
                        ps.setInt(3, inv.getInvigilatorId());
                    } else {
                        ps.setNull(3, java.sql.Types.INTEGER);
                    }
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }

        if (invigilators != null && !invigilators.isEmpty()) {
            String invSql = "INSERT INTO invigilator_assignment "
                + "(exam_id, exam_date, slot, room_id, invigilator_id) VALUES (?,?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(invSql)) {
                for (Map.Entry<Room, Invigilator> e : invigilators.entrySet()) {
                    if (e.getValue() == null) continue;
                    ps.setInt(1, exam.getExamId());
                    ps.setDate(2, Date.valueOf(exam.getExamDate()));
                    ps.setString(3, exam.getSlot());
                    ps.setInt(4, e.getKey().getRoomId());
                    ps.setInt(5, e.getValue().getInvigilatorId());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }

        if (allocations != null && !allocations.isEmpty()) {
            String seatSql = "INSERT INTO allocation "
                + "(exam_id, exam_date, slot, roll_no, room_id, row_no, col_no) VALUES (?,?,?,?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(seatSql)) {
                for (Allocation a : allocations) {
                    ps.setInt(1, exam.getExamId());
                    ps.setDate(2, Date.valueOf(exam.getExamDate()));
                    ps.setString(3, exam.getSlot());
                    ps.setInt(4, a.getStudent().getRollNo());
                    ps.setInt(5, a.getSeat().getRoom().getRoomId());
                    ps.setInt(6, a.getSeat().getRow());
                    ps.setInt(7, a.getSeat().getCol());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
    }

    public static void verifyNoDbOverlap(Connection c, Exam exam, List<Room> assignedRooms,
                                         Map<Room, Invigilator> invigilators,
                                         Collection<Integer> ignoreExamIds) throws SQLException {
        if (!exam.isScheduled()) return;

        Set<Integer> roomIds = new HashSet<>();
        if (assignedRooms != null) {
            for (Room r : assignedRooms) roomIds.add(r.getRoomId());
        }
        Set<Integer> invIds = new HashSet<>();
        if (invigilators != null) {
            for (Invigilator inv : invigilators.values()) {
                if (inv != null) invIds.add(inv.getInvigilatorId());
            }
        }

        String examSql = "SELECT exam_id, subject_code, start_time, end_time, duration_minutes, buffer_minutes, status "
            + "FROM exam WHERE exam_date = ? AND start_time IS NOT NULL AND end_time IS NOT NULL";
        List<Exam> sameDateExams = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(examSql)) {
            ps.setDate(1, Date.valueOf(exam.getExamDate()));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int otherId = rs.getInt("exam_id");
                    if (ignoreExamIds != null && ignoreExamIds.contains(otherId)) continue;
                    ExamStatus st = ExamStatus.fromString(rs.getString("status"));
                    if (st == ExamStatus.UNSCHEDULED) continue;
                    Time sTime = rs.getTime("start_time");
                    Time eTime = rs.getTime("end_time");
                    if (sTime == null || eTime == null) continue;
                    Exam other = new Exam(
                        otherId,
                        rs.getString("subject_code"),
                        exam.getExamDate(),
                        "",
                        sTime.toLocalTime(),
                        eTime.toLocalTime(),
                        rs.getInt("duration_minutes"),
                        rs.getInt("buffer_minutes"),
                        st,
                        ""
                    );
                    if (exam.overlapsWith(other)) {
                        sameDateExams.add(other);
                    }
                }
            }
        }

        if (sameDateExams.isEmpty()) return;

        Set<Integer> examStudents = loadEnrolledRollNumbersInTx(c, exam.getSubjectCode());

        for (Exam other : sameDateExams) {
            if (!examStudents.isEmpty()) {
                if (exam.getSubjectCode().equalsIgnoreCase(other.getSubjectCode())) {
                    throw new AllocationException("Student conflict: duplicate overlapping "
                        + exam.getSubjectCode() + " exam (" + other.getFormattedTimeRange() + ")");
                }
                Set<Integer> otherStudents = loadEnrolledRollNumbersInTx(c, other.getSubjectCode());
                List<Integer> shared = new ArrayList<>();
                for (Integer roll : examStudents) {
                    if (otherStudents.contains(roll)) shared.add(roll);
                }
                if (!shared.isEmpty()) {
                    throw new AllocationException("Student enrollment conflict: " + shared.size()
                        + " student(s) (e.g. Roll #" + shared.get(0) + ") are enrolled in both "
                        + exam.getSubjectCode() + " (" + exam.getFormattedTimeRange() + ") and "
                        + other.getSubjectCode() + " (" + other.getFormattedTimeRange() + ")");
                }
            }
            if (!roomIds.isEmpty()) {
                String rSql = "SELECT r.room_id, r.room_name FROM exam_room_assignment era "
                    + "JOIN room r ON era.room_id = r.room_id WHERE era.exam_id = ?";
                try (PreparedStatement ps = c.prepareStatement(rSql)) {
                    ps.setInt(1, other.getExamId());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            if (roomIds.contains(rs.getInt("room_id"))) {
                                throw new AllocationException("Room conflict: " + rs.getString("room_name")
                                    + " is already booked for " + other.getSubjectCode()
                                    + " (" + other.getFormattedTimeRange() + ")");
                            }
                        }
                    }
                }
            }
            if (!invIds.isEmpty()) {
                String iSql = "SELECT era.invigilator_id, i.name FROM exam_room_assignment era "
                    + "JOIN invigilator i ON era.invigilator_id = i.invigilator_id "
                    + "WHERE era.exam_id = ? AND era.invigilator_id IS NOT NULL";
                try (PreparedStatement ps = c.prepareStatement(iSql)) {
                    ps.setInt(1, other.getExamId());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            if (invIds.contains(rs.getInt("invigilator_id"))) {
                                throw new AllocationException("Invigilator conflict: " + rs.getString("name")
                                    + " is already supervising " + other.getSubjectCode()
                                    + " (" + other.getFormattedTimeRange() + ")");
                            }
                        }
                    }
                }
            }
        }
    }

    private static Set<Integer> loadEnrolledRollNumbersInTx(Connection c, String subjectCode) throws SQLException {
        Set<Integer> rolls = new HashSet<>();
        if (subjectCode == null || subjectCode.isBlank()) return rolls;
        String code = subjectCode.trim().toUpperCase();
        String sql = "SELECT DISTINCT s.roll_no FROM student s "
            + "LEFT JOIN student_enrollment se ON s.roll_no = se.roll_no "
            + "WHERE (se.subject_code IS NOT NULL AND UPPER(TRIM(se.subject_code)) = ?) "
            + "OR (se.subject_code IS NULL AND UPPER(TRIM(s.subject_code)) = ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, code);
            ps.setString(2, code);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rolls.add(rs.getInt("roll_no"));
            }
        }
        return rolls;
    }

    public static void clearExamInTx(Connection c, int examId) throws SQLException {
        for (String table : new String[]{"invigilator_assignment", "allocation", "exam_room_assignment"}) {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + table + " WHERE exam_id = ?")) {
                ps.setInt(1, examId);
                ps.executeUpdate();
            }
        }
    }

    public void deleteExamAllocation(int examId) {
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                clearExamInTx(c, examId);
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not clear exam allocation: " + e.getMessage(), e);
        }
    }

    public void deleteSession(LocalDate date, String slot) {
        try (Connection c = DBConnection.getConnection()) {
            clear(c, date, slot);
        } catch (SQLException e) {
            throw new DatabaseException("Could not clear session: " + e.getMessage(), e);
        }
    }

    private void clear(Connection c, LocalDate date, String slot) throws SQLException {
        for (String table : new String[]{"invigilator_assignment", "allocation"}) {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM " + table + " WHERE exam_date = ? AND slot = ? AND exam_id IS NULL")) {
                ps.setDate(1, Date.valueOf(date));
                ps.setString(2, slot);
                ps.executeUpdate();
            }
        }
    }

    public List<Allocation> findBySession(LocalDate date, String slot) {
        String sql = "SELECT a.exam_id, a.exam_date, a.slot, a.roll_no, s.name, "
            + "COALESCE(e.subject_code, s.subject_code) AS effective_subject, "
            + "r.room_id, r.room_name, r.total_rows, r.total_cols, a.row_no, a.col_no "
            + "FROM allocation a "
            + "JOIN student s ON a.roll_no = s.roll_no "
            + "JOIN room r ON a.room_id = r.room_id "
            + "LEFT JOIN exam e ON a.exam_id = e.exam_id "
            + "WHERE a.exam_date = ? AND a.slot = ? "
            + "ORDER BY r.room_id, a.row_no, a.col_no";
        return queryAllocations(sql, ps -> {
            ps.setDate(1, Date.valueOf(date));
            ps.setString(2, slot);
        });
    }

    public List<Allocation> findByExam(int examId) {
        String sql = "SELECT a.exam_id, a.exam_date, a.slot, a.roll_no, s.name, "
            + "COALESCE(e.subject_code, s.subject_code) AS effective_subject, "
            + "r.room_id, r.room_name, r.total_rows, r.total_cols, a.row_no, a.col_no "
            + "FROM allocation a "
            + "JOIN student s ON a.roll_no = s.roll_no "
            + "JOIN room r ON a.room_id = r.room_id "
            + "LEFT JOIN exam e ON a.exam_id = e.exam_id "
            + "WHERE a.exam_id = ? "
            + "ORDER BY r.room_id, a.row_no, a.col_no";
        return queryAllocations(sql, ps -> ps.setInt(1, examId));
    }

    public List<Allocation> findByDate(LocalDate date) {
        String sql = "SELECT a.exam_id, a.exam_date, a.slot, a.roll_no, s.name, "
            + "COALESCE(e.subject_code, s.subject_code) AS effective_subject, "
            + "r.room_id, r.room_name, r.total_rows, r.total_cols, a.row_no, a.col_no "
            + "FROM allocation a "
            + "JOIN student s ON a.roll_no = s.roll_no "
            + "JOIN room r ON a.room_id = r.room_id "
            + "LEFT JOIN exam e ON a.exam_id = e.exam_id "
            + "WHERE a.exam_date = ? "
            + "ORDER BY a.slot, r.room_id, a.row_no, a.col_no";
        return queryAllocations(sql, ps -> ps.setDate(1, Date.valueOf(date)));
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    private List<Allocation> queryAllocations(String sql, StatementBinder binder) {
        List<Allocation> list = new ArrayList<>();
        Map<Integer, Room> rooms = new HashMap<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int roomId = rs.getInt("room_id");
                    Room room = rooms.get(roomId);
                    if (room == null) {
                        room = new Room(roomId, rs.getString("room_name"),
                            rs.getInt("total_rows"), rs.getInt("total_cols"));
                        rooms.put(roomId, room);
                    }
                    Student student = new Student(rs.getInt("roll_no"), rs.getString("name"),
                        rs.getString("effective_subject"));
                    Seat seat = new Seat(room, rs.getInt("row_no"), rs.getInt("col_no"));
                    int rawExamId = rs.getInt("exam_id");
                    Integer examId = rs.wasNull() ? null : rawExamId;
                    LocalDate d = rs.getDate("exam_date").toLocalDate();
                    String s = rs.getString("slot");
                    list.add(new Allocation(examId, d, s, student, seat));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load allocation: " + e.getMessage(), e);
        }
        return list;
    }

    // room_id -> invigilator name, for one legacy session
    public Map<Integer, String> findInvigilators(LocalDate date, String slot) {
        String sql = "SELECT ia.room_id, i.name FROM invigilator_assignment ia "
            + "JOIN invigilator i ON ia.invigilator_id = i.invigilator_id "
            + "WHERE ia.exam_date = ? AND ia.slot = ? ORDER BY ia.room_id";
        Map<Integer, String> map = new LinkedHashMap<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(date));
            ps.setString(2, slot);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) map.put(rs.getInt("room_id"), rs.getString("name"));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load invigilators: " + e.getMessage(), e);
        }
        return map;
    }

    // room_id -> invigilator name, for one interval exam
    public Map<Integer, String> findInvigilatorsByExam(int examId) {
        String sql = "SELECT era.room_id, i.name FROM exam_room_assignment era "
            + "JOIN invigilator i ON era.invigilator_id = i.invigilator_id "
            + "WHERE era.exam_id = ? ORDER BY era.room_id";
        Map<Integer, String> map = new LinkedHashMap<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, examId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) map.put(rs.getInt("room_id"), rs.getString("name"));
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load exam invigilators: " + e.getMessage(), e);
        }
        return map;
    }
}
