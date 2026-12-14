package service;

import dao.AllocationDAO;
import dao.ExamDAO;
import exception.ValidationException;
import model.Allocation;
import model.Exam;
import model.Room;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ReportService {
    public static class SessionReport {
        public final LocalDate date;
        public final String slot;
        public final Exam exam;
        public final int totalSeated;
        public final Map<Room, List<Allocation>> byRoom;
        public final Map<Integer, String> invigilators;

        public SessionReport(LocalDate date, String slot, int totalSeated,
                             Map<Room, List<Allocation>> byRoom, Map<Integer, String> invigilators) {
            this(date, slot, null, totalSeated, byRoom, invigilators);
        }

        public SessionReport(LocalDate date, String slot, Exam exam, int totalSeated,
                             Map<Room, List<Allocation>> byRoom, Map<Integer, String> invigilators) {
            this.date = date;
            this.slot = slot;
            this.exam = exam;
            this.totalSeated = totalSeated;
            this.byRoom = byRoom;
            this.invigilators = invigilators;
        }
    }

    private final AllocationDAO dao = new AllocationDAO();
    private final ExamDAO examDAO = new ExamDAO();

    public SessionReport getSessionReport(LocalDate date, String slot) {
        ExamService.checkSlot(slot);
        List<Allocation> list = load(date, slot);
        Map<Integer, String> invigilators = dao.findInvigilators(date, slot);
        return buildReport(date, slot, null, list, invigilators);
    }

    public SessionReport getExamReport(int examId) {
        Exam exam = examDAO.findById(examId)
            .orElseThrow(() -> new ValidationException("Exam #" + examId + " not found"));
        List<Allocation> list = dao.findByExam(examId);
        if (list.isEmpty()) {
            throw new ValidationException("No seat allocation saved yet for " + exam.getSubjectCode()
                + " (" + exam.getFormattedTimeRange() + "). Allocate it from the Allocation tab first.");
        }
        Map<Integer, String> invigilators = dao.findInvigilatorsByExam(examId);
        return buildReport(exam.getExamDate(), exam.getSlot(), exam, list, invigilators);
    }

    private SessionReport buildReport(LocalDate date, String slot, Exam exam,
                                      List<Allocation> list, Map<Integer, String> invigilators) {
        Map<Room, List<Allocation>> byRoom = new LinkedHashMap<>();
        for (Allocation a : list) {
            byRoom.computeIfAbsent(a.getSeat().getRoom(), k -> new ArrayList<>()).add(a);
        }
        return new SessionReport(date, slot, exam, list.size(), byRoom, invigilators);
    }

    public String seatingChart(LocalDate date, String slot) {
        return formatSeatingChart(getSessionReport(date, slot));
    }

    public String formatSeatingChart(SessionReport report) {
        StringBuilder sb = new StringBuilder();
        if (report.exam != null) {
            sb.append("EXAM SEATING CHART   ").append(report.exam.getSubjectCode())
                .append("   ").append(report.date)
                .append("   ").append(report.exam.getFormattedTimeRange())
                .append(" (").append(report.exam.getFormattedDuration()).append(")\n");
        } else {
            sb.append("SEATING CHART   ").append(report.date).append("   ").append(report.slot).append("\n");
        }
        sb.append("Students seated: ").append(report.totalSeated).append("\n\n");
        for (Map.Entry<Room, List<Allocation>> e : report.byRoom.entrySet()) {
            Room room = e.getKey();
            String[][] cells = new String[room.getRows()][room.getCols()];
            for (Allocation a : e.getValue()) {
                cells[a.getSeat().getRow() - 1][a.getSeat().getCol() - 1] =
                    a.getStudent().getRollNo() + " (" + a.getStudent().getSubjectCode() + ")";
            }
            sb.append(room.getRoomName()).append("  [").append(room.getRows()).append("x")
                .append(room.getCols()).append("]   Invigilator: ")
                .append(report.invigilators.getOrDefault(room.getRoomId(), "(none)")).append("\n");
            for (int r = 0; r < room.getRows(); r++) {
                for (int c = 0; c < room.getCols(); c++) {
                    sb.append(String.format("%-16s", cells[r][c] == null ? "-" : cells[r][c]));
                }
                sb.append("\n");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    public Path exportCsv(LocalDate date, String slot) {
        ExamService.checkSlot(slot);
        List<Allocation> list = load(date, slot);
        Map<Integer, String> invigilators = dao.findInvigilators(date, slot);
        List<String> lines = new ArrayList<>();
        lines.add("Date,Slot,Room,Row,Col,RollNo,Name,Subject,Invigilator");
        for (Allocation a : list) {
            Room room = a.getSeat().getRoom();
            lines.add(String.join(",",
                date.toString(), slot, csv(room.getRoomName()),
                String.valueOf(a.getSeat().getRow()), String.valueOf(a.getSeat().getCol()),
                String.valueOf(a.getStudent().getRollNo()), csv(a.getStudent().getName()),
                csv(a.getStudent().getSubjectCode()),
                csv(invigilators.getOrDefault(room.getRoomId(), ""))));
        }
        return writeCsvFile("seating_" + date + "_" + slot + ".csv", lines);
    }

    public Path exportExamCsv(int examId) {
        SessionReport report = getExamReport(examId);
        Exam exam = report.exam;
        List<String> lines = new ArrayList<>();
        lines.add("ExamID,Date,StartTime,EndTime,DurationMinutes,Room,Row,Col,RollNo,Name,Subject,Invigilator");
        for (Map.Entry<Room, List<Allocation>> e : report.byRoom.entrySet()) {
            Room room = e.getKey();
            String inv = report.invigilators.getOrDefault(room.getRoomId(), "");
            for (Allocation a : e.getValue()) {
                lines.add(String.join(",",
                    String.valueOf(exam.getExamId()),
                    exam.getExamDate().toString(),
                    exam.getStartTime() != null ? exam.getStartTime().toString() : "",
                    exam.getEndTime() != null ? exam.getEndTime().toString() : "",
                    String.valueOf(exam.getDurationMinutes()),
                    csv(room.getRoomName()),
                    String.valueOf(a.getSeat().getRow()),
                    String.valueOf(a.getSeat().getCol()),
                    String.valueOf(a.getStudent().getRollNo()),
                    csv(a.getStudent().getName()),
                    csv(a.getStudent().getSubjectCode()),
                    csv(inv)
                ));
            }
        }
        String safeSub = exam.getSubjectCode().replaceAll("[^A-Za-z0-9_-]", "_");
        return writeCsvFile("seating_exam_" + exam.getExamId() + "_" + safeSub + "_" + exam.getExamDate() + ".csv", lines);
    }

    private Path writeCsvFile(String fileName, List<String> lines) {
        try {
            Path dir = Paths.get("reports");
            Files.createDirectories(dir);
            Path file = dir.resolve(fileName);
            Files.write(file, lines, StandardCharsets.UTF_8);
            return file;
        } catch (IOException e) {
            throw new IllegalStateException("Could not write CSV: " + e.getMessage(), e);
        }
    }

    private List<Allocation> load(LocalDate date, String slot) {
        List<Allocation> list = dao.findBySession(date, slot);
        if (list.isEmpty()) {
            throw new ValidationException("No allocation is saved for " + date + " (" + slot
                + "). Run it from the Allocation tab first.");
        }
        return list;
    }

    // wrap in quotes so a comma inside a name cannot break the columns
    private String csv(String text) {
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
