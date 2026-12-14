package dao;

import database.DBConnection;
import exception.DatabaseException;
import model.Allocation;
import model.Exam;
import model.ExamAssignment;
import model.ExamStatus;
import model.Invigilator;
import model.Room;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ExamDAO {
    private static final String BASE_SELECT =
        "SELECT exam_id, subject_code, exam_date, slot, start_time, end_time, "
            + "duration_minutes, buffer_minutes, status, schedule_notes FROM exam ";

    public int insert(Exam e) {
        String sql = "INSERT INTO exam (subject_code, exam_date, slot, start_time, end_time, "
            + "duration_minutes, buffer_minutes, status, schedule_notes) VALUES (?,?,?,?,?,?,?,?,?)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindExamParams(ps, e);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
            return 0;
        } catch (SQLException ex) {
            throw new DatabaseException("Could not save exam: " + ex.getMessage(), ex);
        }
    }

    public void update(Exam e) {
        String sql = "UPDATE exam SET subject_code = ?, exam_date = ?, slot = ?, start_time = ?, "
            + "end_time = ?, duration_minutes = ?, buffer_minutes = ?, status = ?, schedule_notes = ? "
            + "WHERE exam_id = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            bindExamParams(ps, e);
            ps.setInt(10, e.getExamId());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DatabaseException("Could not update exam: " + ex.getMessage(), ex);
        }
    }

    public void updateStatus(int examId, ExamStatus status, String notes) {
        String sql = "UPDATE exam SET status = ?, schedule_notes = ? WHERE exam_id = ?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status.name());
            if (notes == null || notes.isBlank()) {
                ps.setNull(2, Types.VARCHAR);
            } else {
                ps.setString(2, notes);
            }
            ps.setInt(3, examId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DatabaseException("Could not update exam status: " + ex.getMessage(), ex);
        }
    }

    public void delete(int examId) {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM exam WHERE exam_id = ?")) {
            ps.setInt(1, examId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Could not delete exam: " + e.getMessage(), e);
        }
    }

    public Optional<Exam> findById(int examId) {
        List<Exam> list = query(BASE_SELECT + "WHERE exam_id = ?", ps -> ps.setInt(1, examId));
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public List<Exam> findAll() {
        return query(
            BASE_SELECT + "ORDER BY exam_date IS NULL, exam_date, start_time IS NULL, start_time, subject_code, exam_id",
            null
        );
    }

    public List<Exam> findByDate(LocalDate date) {
        return query(
            BASE_SELECT + "WHERE exam_date = ? ORDER BY start_time IS NULL, start_time, subject_code, exam_id",
            ps -> ps.setDate(1, Date.valueOf(date))
        );
    }

    public List<Exam> findBySession(LocalDate date, String slot) {
        return query(
            BASE_SELECT + "WHERE exam_date = ? AND slot = ? ORDER BY start_time IS NULL, start_time, subject_code",
            ps -> {
                ps.setDate(1, Date.valueOf(date));
                ps.setString(2, slot);
            }
        );
    }

    public Map<Integer, ExamAssignment> findAllAssignments() {
        List<Exam> exams = findAll();
        Map<Integer, List<Room>> roomsByExam = new LinkedHashMap<>();
        Map<Integer, Map<Room, Invigilator>> invigsByExam = new LinkedHashMap<>();

        String sql = "SELECT era.exam_id, r.room_id, r.room_name, r.total_rows, r.total_cols, "
            + "i.invigilator_id, i.name AS invig_name "
            + "FROM exam_room_assignment era "
            + "JOIN room r ON era.room_id = r.room_id "
            + "LEFT JOIN invigilator i ON era.invigilator_id = i.invigilator_id "
            + "ORDER BY era.exam_id, r.room_id";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int examId = rs.getInt("exam_id");
                Room room = new Room(
                    rs.getInt("room_id"),
                    rs.getString("room_name"),
                    rs.getInt("total_rows"),
                    rs.getInt("total_cols")
                );
                roomsByExam.computeIfAbsent(examId, k -> new ArrayList<>()).add(room);
                int invId = rs.getInt("invigilator_id");
                if (!rs.wasNull()) {
                    Invigilator inv = new Invigilator(invId, rs.getString("invig_name"));
                    invigsByExam.computeIfAbsent(examId, k -> new LinkedHashMap<>()).put(room, inv);
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load exam room assignments: " + e.getMessage(), e);
        }

        Map<Integer, ExamAssignment> result = new LinkedHashMap<>();
        for (Exam exam : exams) {
            List<Room> rooms = roomsByExam.getOrDefault(exam.getExamId(), Collections.emptyList());
            Map<Room, Invigilator> invs = invigsByExam.getOrDefault(exam.getExamId(), Collections.emptyMap());
            result.put(exam.getExamId(), new ExamAssignment(exam, rooms, invs));
        }
        return result;
    }

    public Optional<ExamAssignment> findAssignmentByExamId(int examId) {
        ExamAssignment assignment = findAllAssignments().get(examId);
        return Optional.ofNullable(assignment);
    }

    public static final class ExamPersistenceItem {
        public final Exam exam;
        public final List<Room> rooms;
        public final Map<Room, Invigilator> invigilators;
        public final List<Allocation> allocations;

        public ExamPersistenceItem(Exam exam, List<Room> rooms,
                                   Map<Room, Invigilator> invigilators,
                                   List<Allocation> allocations) {
            this.exam = exam;
            this.rooms = rooms == null ? Collections.emptyList() : rooms;
            this.invigilators = invigilators == null ? Collections.emptyMap() : invigilators;
            this.allocations = allocations == null ? Collections.emptyList() : allocations;
        }
    }

    /**
     * Atomically saves updated/new exams along with their room, invigilator, and seat assignments.
     * Existing examIds are updated; exams with examId <= 0 are inserted.
     */
    public List<Exam> saveScheduleBatch(List<ExamPersistenceItem> items) {
        String insertSql = "INSERT INTO exam (subject_code, exam_date, slot, start_time, end_time, "
            + "duration_minutes, buffer_minutes, status, schedule_notes) VALUES (?,?,?,?,?,?,?,?,?)";
        String updateSql = "UPDATE exam SET subject_code = ?, exam_date = ?, slot = ?, start_time = ?, "
            + "end_time = ?, duration_minutes = ?, buffer_minutes = ?, status = ?, schedule_notes = ? "
            + "WHERE exam_id = ?";
        List<Exam> persisted = new ArrayList<>();
        java.util.Set<Integer> batchIds = new java.util.HashSet<>();
        for (ExamPersistenceItem item : items) {
            if (item.exam.getExamId() > 0) batchIds.add(item.exam.getExamId());
        }

        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                for (ExamPersistenceItem item : items) {
                    Exam e = item.exam;
                    int id = e.getExamId();
                    if (id <= 0) {
                        try (PreparedStatement ps = c.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                            bindExamParams(ps, e);
                            ps.executeUpdate();
                            try (ResultSet keys = ps.getGeneratedKeys()) {
                                if (keys.next()) id = keys.getInt(1);
                            }
                        }
                        batchIds.add(id);
                    } else {
                        try (PreparedStatement ps = c.prepareStatement(updateSql)) {
                            bindExamParams(ps, e);
                            ps.setInt(10, id);
                            ps.executeUpdate();
                        }
                    }

                    Exam savedExam = new Exam(
                        id, e.getSubjectCode(), e.getExamDate(), e.getSlot(),
                        e.getStartTime(), e.getEndTime(), e.getDurationMinutes(),
                        e.getBufferMinutes(), e.getStatus(), e.getScheduleNotes()
                    );
                    persisted.add(savedExam);

                    if (savedExam.isScheduled()) {
                        AllocationDAO.verifyNoDbOverlap(c, savedExam, item.rooms, item.invigilators, batchIds);
                        AllocationDAO.saveExamAllocationInTx(c, savedExam, item.rooms, item.invigilators, item.allocations);
                    } else {
                        AllocationDAO.clearExamInTx(c, id);
                    }
                }
                c.commit();
                return persisted;
            } catch (SQLException | RuntimeException ex) {
                try { c.rollback(); } catch (SQLException ignored) {}
                if (ex instanceof RuntimeException) throw (RuntimeException) ex;
                throw new DatabaseException("Could not save scheduled batch: " + ex.getMessage(), ex);
            }
        } catch (SQLException ex) {
            throw new DatabaseException("Could not open schedule batch transaction: " + ex.getMessage(), ex);
        }
    }

    private static void bindExamParams(PreparedStatement ps, Exam e) throws SQLException {
        ps.setString(1, e.getSubjectCode());
        if (e.getExamDate() != null) {
            ps.setDate(2, Date.valueOf(e.getExamDate()));
        } else {
            ps.setNull(2, Types.DATE);
        }
        ps.setString(3, e.getSlot());
        if (e.getStartTime() != null) {
            ps.setTime(4, Time.valueOf(e.getStartTime()));
        } else {
            ps.setNull(4, Types.TIME);
        }
        if (e.getEndTime() != null) {
            ps.setTime(5, Time.valueOf(e.getEndTime()));
        } else {
            ps.setNull(5, Types.TIME);
        }
        ps.setInt(6, e.getDurationMinutes());
        ps.setInt(7, e.getBufferMinutes());
        ps.setString(8, e.getStatus().name());
        if (e.getScheduleNotes() == null || e.getScheduleNotes().isBlank()) {
            ps.setNull(9, Types.VARCHAR);
        } else {
            ps.setString(9, e.getScheduleNotes());
        }
    }

    @FunctionalInterface
    private interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    private List<Exam> query(String sql, Binder binder) {
        List<Exam> list = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            if (binder != null) binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Date d = rs.getDate("exam_date");
                    Time st = rs.getTime("start_time");
                    Time et = rs.getTime("end_time");
                    LocalDate examDate = d == null ? null : d.toLocalDate();
                    LocalTime startTime = st == null ? null : st.toLocalTime();
                    LocalTime endTime = et == null ? null : et.toLocalTime();
                    list.add(new Exam(
                        rs.getInt("exam_id"),
                        rs.getString("subject_code"),
                        examDate,
                        rs.getString("slot"),
                        startTime,
                        endTime,
                        rs.getInt("duration_minutes"),
                        rs.getInt("buffer_minutes"),
                        ExamStatus.fromString(rs.getString("status")),
                        rs.getString("schedule_notes")
                    ));
                }
            }
        } catch (SQLException e) {
            throw new DatabaseException("Could not load exams: " + e.getMessage(), e);
        }
        return list;
    }
}
