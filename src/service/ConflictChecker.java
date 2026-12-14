package service;

import model.Allocation;
import model.Exam;
import model.ExamAssignment;
import model.Invigilator;
import model.Room;
import model.Seat;
import model.Student;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ConflictChecker {
    // Hard errors: the allocation must be rejected
    public List<String> findErrors(List<Allocation> list) {
        List<String> errors = new ArrayList<>();
        Set<Integer> seenStudents = new HashSet<>();
        Set<String> seenSeats = new HashSet<>();
        for (Allocation a : list) {
            Seat seat = a.getSeat();
            Room room = seat.getRoom();
            int roll = a.getStudent().getRollNo();
            if (!seenStudents.add(roll)) {
                errors.add("Student " + roll + " is seated twice");
            }
            if (!seenSeats.add(key(seat))) {
                errors.add("Seat used twice: " + seat);
            }
            if (seat.getRow() < 1 || seat.getRow() > room.getRows()
                || seat.getCol() < 1 || seat.getCol() > room.getCols()) {
                errors.add("Seat outside room layout: " + seat);
            }
        }
        return errors;
    }

    // Soft warnings: allowed, but shown to the admin
    public List<String> findWarnings(List<Allocation> list) {
        Map<String, Allocation> grid = new HashMap<>();
        for (Allocation a : list) grid.put(key(a.getSeat()), a);
        List<String> warnings = new ArrayList<>();
        for (Allocation a : list) {
            Seat s = a.getSeat();
            checkNeighbour(grid, a, s.getRoom().getRoomId(), s.getRow(), s.getCol() + 1, warnings);
            checkNeighbour(grid, a, s.getRoom().getRoomId(), s.getRow() + 1, s.getCol(), warnings);
        }
        return warnings;
    }

    /**
     * Independent verification of temporal and resource constraints across a full exam schedule:
     * validates start/end/duration integrity, room capacity, invigilator coverage,
     * student/room/invigilator time-interval overlaps, and per-exam spatial seating.
     */
    public List<String> findScheduleErrors(List<ExamAssignment> assignments,
                                           List<Student> allStudents,
                                           Map<Integer, List<Allocation>> allocationsByExamId) {
        List<String> errors = new ArrayList<>();
        Map<String, List<Student>> bySubject = indexBySubject(allStudents);

        List<ExamAssignment> scheduled = new ArrayList<>();
        for (ExamAssignment ea : assignments) {
            Exam exam = ea.getExam();
            if (!exam.isScheduled()) continue;
            scheduled.add(ea);

            // 1. Time & duration integrity
            if (exam.getDurationMinutes() < 15 || exam.getDurationMinutes() > 720) {
                errors.add(exam.getSubjectCode() + ": invalid duration " + exam.getDurationMinutes() + " min");
            } else {
                LocalTime expectedEnd = Exam.calculateEndTime(exam.getStartTime(), exam.getDurationMinutes());
                if (!expectedEnd.equals(exam.getEndTime())) {
                    errors.add(exam.getSubjectCode() + ": end time " + exam.getEndTime()
                        + " does not match start " + exam.getStartTime() + " + " + exam.getDurationMinutes() + "m");
                }
            }

            // 2. Room capacity & invigilator coverage (when rooms are assigned)
            List<Student> cohort = bySubject.getOrDefault(exam.getSubjectCode(), Collections.emptyList());
            if (!ea.getRooms().isEmpty()) {
                int cap = ea.totalAssignedCapacity();
                if (cap < cohort.size()) {
                    errors.add(exam.getSubjectCode() + " (" + exam.getFormattedTimeRange()
                        + "): assigned rooms hold " + cap + " seats, need " + cohort.size());
                }
                Set<Integer> seenInvigInExam = new HashSet<>();
                for (Room r : ea.getRooms()) {
                    Invigilator inv = ea.getInvigilators().get(r);
                    if (inv == null) {
                        errors.add(exam.getSubjectCode() + ": room " + r.getRoomName() + " has no invigilator assigned");
                    } else if (!seenInvigInExam.add(inv.getInvigilatorId())) {
                        errors.add(exam.getSubjectCode() + ": invigilator " + inv.getName()
                            + " assigned to multiple rooms in the same exam");
                    }
                }
            }

            // 3. Spatial seat integrity (if allocations provided)
            if (allocationsByExamId != null && exam.getExamId() > 0) {
                List<Allocation> examAllocs = allocationsByExamId.get(exam.getExamId());
                if (examAllocs != null && !examAllocs.isEmpty()) {
                    for (String seatErr : findErrors(examAllocs)) {
                        errors.add(exam.getSubjectCode() + " seating: " + seatErr);
                    }
                }
            }
        }

        // 4. Pairwise temporal overlap checks
        for (int i = 0; i < scheduled.size(); i++) {
            for (int j = i + 1; j < scheduled.size(); j++) {
                checkPairwiseOverlap(scheduled.get(i), scheduled.get(j), bySubject, errors);
            }
        }
        return errors;
    }

    /**
     * Validates placing or modifying a single exam against existing scheduled exams
     * (checking candidate invariants and pairwise overlaps involving the candidate only).
     */
    public List<String> validateCandidatePlacement(Exam candidate,
                                                   List<Room> candidateRooms,
                                                   Map<Room, Invigilator> candidateInvigilators,
                                                   List<ExamAssignment> existingAssignments,
                                                   List<Student> allStudents) {
        List<String> errors = new ArrayList<>();
        Map<String, List<Student>> bySubject = indexBySubject(allStudents);
        ExamAssignment candidateAssignment = new ExamAssignment(
            candidate,
            candidateRooms == null ? Collections.emptyList() : candidateRooms,
            candidateInvigilators == null ? Collections.emptyMap() : candidateInvigilators
        );

        // Single-exam invariants for candidate
        errors.addAll(findScheduleErrors(
            Collections.singletonList(candidateAssignment), allStudents, Collections.emptyMap()
        ));

        // Pairwise overlaps strictly between candidate and each other exam
        if (candidate.isScheduled()) {
            for (ExamAssignment ea : existingAssignments) {
                if (candidate.getExamId() > 0 && ea.getExam().getExamId() == candidate.getExamId()) {
                    continue;
                }
                checkPairwiseOverlap(candidateAssignment, ea, bySubject, errors);
            }
        }
        return errors;
    }

    private void checkPairwiseOverlap(ExamAssignment a, ExamAssignment b,
                                      Map<String, List<Student>> bySubject, List<String> errors) {
        Exam ea = a.getExam();
        Exam eb = b.getExam();
        if (!ea.overlapsWith(eb)) return;

        // Student overlap
        if (ea.getSubjectCode().equalsIgnoreCase(eb.getSubjectCode())) {
            errors.add("Student conflict: duplicate overlapping " + ea.getSubjectCode() + " exams on "
                + ea.getExamDate() + " (" + ea.getFormattedTimeRange() + " vs " + eb.getFormattedTimeRange() + ")");
        } else {
            List<Student> studsA = bySubject.getOrDefault(ea.getSubjectCode(), Collections.emptyList());
            List<Student> studsB = bySubject.getOrDefault(eb.getSubjectCode(), Collections.emptyList());
            Set<Integer> rollsB = new HashSet<>();
            for (Student s : studsB) rollsB.add(s.getRollNo());
            List<String> shared = new ArrayList<>();
            for (Student s : studsA) {
                if (rollsB.contains(s.getRollNo())) {
                    shared.add(s.getRollNo() + " (" + s.getName() + ")");
                }
            }
            if (!shared.isEmpty()) {
                String preview = shared.size() <= 3
                    ? String.join(", ", shared)
                    : String.join(", ", shared.subList(0, 3)) + " +" + (shared.size() - 3) + " more";
                errors.add("Student overlap on " + ea.getExamDate() + ": " + ea.getSubjectCode()
                    + " (" + ea.getFormattedTimeRange() + ") and " + eb.getSubjectCode()
                    + " (" + eb.getFormattedTimeRange() + ") share " + shared.size()
                    + " student(s): " + preview);
            }
        }

        // Room overlap
        Set<Integer> roomsA = new HashSet<>();
        for (Room r : a.getRooms()) roomsA.add(r.getRoomId());
        for (Room r : b.getRooms()) {
            if (roomsA.contains(r.getRoomId())) {
                errors.add("Room overlap on " + ea.getExamDate() + ": " + r.getRoomName()
                    + " double-booked for " + ea.getSubjectCode() + " (" + ea.getFormattedTimeRange()
                    + ") and " + eb.getSubjectCode() + " (" + eb.getFormattedTimeRange() + ")");
            }
        }

        // Invigilator overlap
        Set<Integer> invigsA = new HashSet<>();
        for (Invigilator inv : a.getInvigilators().values()) {
            if (inv != null) invigsA.add(inv.getInvigilatorId());
        }
        for (Invigilator inv : b.getInvigilators().values()) {
            if (inv != null && invigsA.contains(inv.getInvigilatorId())) {
                errors.add("Invigilator overlap on " + ea.getExamDate() + ": " + inv.getName()
                    + " double-booked for " + ea.getSubjectCode() + " (" + ea.getFormattedTimeRange()
                    + ") and " + eb.getSubjectCode() + " (" + eb.getFormattedTimeRange() + ")");
            }
        }
    }

    private Map<String, List<Student>> indexBySubject(List<Student> allStudents) {
        Map<String, List<Student>> map = new HashMap<>();
        if (allStudents == null) return map;
        for (Student s : allStudents) {
            Set<String> subs = new HashSet<>(s.getEnrolledSubjects());
            if (!s.getSubjectCode().isEmpty()) subs.add(s.getSubjectCode());
            for (String code : subs) {
                map.computeIfAbsent(code, k -> new ArrayList<>()).add(s);
            }
        }
        return map;
    }

    private void checkNeighbour(Map<String, Allocation> grid, Allocation a,
                                int roomId, int row, int col, List<String> out) {
        Allocation other = grid.get(roomId + ":" + row + ":" + col);
        if (other != null && other.getStudent().getSubjectCode()
            .equals(a.getStudent().getSubjectCode())) {
            out.add("Same subject side by side: " + a.getStudent().getRollNo()
                + " and " + other.getStudent().getRollNo() + " in " + a.getSeat().getRoom().getRoomName());
        }
    }

    private String key(Seat seat) {
        return seat.getRoom().getRoomId() + ":" + seat.getRow() + ":" + seat.getCol();
    }
}
