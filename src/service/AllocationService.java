package service;

import allocation.ExamScheduler;
import allocation.SeatingAlgorithm;
import dao.AllocationDAO;
import dao.ExamDAO;
import dao.InvigilatorDAO;
import dao.RoomDAO;
import dao.StudentDAO;
import exception.AllocationException;
import exception.ValidationException;
import model.Allocation;
import model.Exam;
import model.ExamAssignment;
import model.Invigilator;
import model.Room;
import model.Student;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class AllocationService {
    public static class Result {
        public final List<Allocation> allocations;
        public final List<String> warnings;
        public final Map<Room, Invigilator> invigilators;

        public Result(List<Allocation> allocations, List<String> warnings,
                      Map<Room, Invigilator> invigilators) {
            this.allocations = allocations;
            this.warnings = warnings;
            this.invigilators = invigilators;
        }
    }

    public static class AvailabilitySnapshot {
        public final List<Room> freeRooms;
        public final List<Room> busyRooms;
        public final List<Invigilator> freeInvigilators;
        public final List<Invigilator> busyInvigilators;
        public final int enrolledStudentCount;

        public AvailabilitySnapshot(List<Room> freeRooms, List<Room> busyRooms,
                                    List<Invigilator> freeInvigilators, List<Invigilator> busyInvigilators,
                                    int enrolledStudentCount) {
            this.freeRooms = freeRooms;
            this.busyRooms = busyRooms;
            this.freeInvigilators = freeInvigilators;
            this.busyInvigilators = busyInvigilators;
            this.enrolledStudentCount = enrolledStudentCount;
        }
    }

    private final ExamDAO examDAO = new ExamDAO();
    private final StudentDAO studentDAO = new StudentDAO();
    private final RoomDAO roomDAO = new RoomDAO();
    private final InvigilatorDAO invigilatorDAO = new InvigilatorDAO();
    private final AllocationDAO allocationDAO = new AllocationDAO();
    private final SeatingAlgorithm algorithm = new SeatingAlgorithm();
    private final ExamScheduler scheduler = new ExamScheduler();
    private final ConflictChecker checker = new ConflictChecker();

    public Result allocateSession(LocalDate date, String slot) {
        ExamService.checkSlot(slot);
        // 1. exams in this session -> subjects
        List<Exam> exams = examDAO.findBySession(date, slot);
        if (exams.isEmpty()) {
            throw new ValidationException("No exams are scheduled on " + date + " (" + slot + ")");
        }
        Set<String> subjects = new TreeSet<>();
        for (Exam e : exams) subjects.add(e.getSubjectCode());
        // 2. students of those subjects, and all rooms
        List<Student> students = studentDAO.findBySubjects(subjects);
        if (students.isEmpty()) {
            throw new ValidationException("No students are registered for " + subjects);
        }
        List<Room> rooms = roomDAO.findAll();
        if (rooms.isEmpty()) throw new ValidationException("Add at least one room first");
        // 3. seating (throws RoomFullException when seats are not enough)
        List<Allocation> allocations = algorithm.allocate(date, slot, students, rooms);
        // 4. errors cancel everything, warnings are only reported
        List<String> errors = checker.findErrors(allocations);
        if (!errors.isEmpty()) {
            throw new AllocationException("Allocation rejected: " + errors);
        }
        List<String> warnings = checker.findWarnings(allocations);
        // 5. one invigilator per room that is actually used
        Set<Room> usedRooms = new LinkedHashSet<>();
        for (Allocation a : allocations) usedRooms.add(a.getSeat().getRoom());
        List<Invigilator> pool = invigilatorDAO.findAll();
        if (pool.size() < usedRooms.size()) {
            throw new AllocationException(usedRooms.size() + " rooms are in use but only "
                + pool.size() + " invigilators exist. Add more invigilators.");
        }
        Map<Room, Invigilator> assignment = new LinkedHashMap<>();
        int next = 0;
        for (Room room : usedRooms) assignment.put(room, pool.get(next++));
        // 6. save everything in one transaction
        allocationDAO.saveSession(date, slot, allocations, assignment);
        return new Result(allocations, warnings, assignment);
    }

    public void clearSession(LocalDate date, String slot) {
        ExamService.checkSlot(slot);
        allocationDAO.deleteSession(date, slot);
    }

    public AvailabilitySnapshot getAvailabilityForExam(Exam exam) {
        if (exam == null || !exam.isScheduled()) {
            throw new ValidationException("Exam must have date, start time, and end time");
        }
        List<Room> allRooms = roomDAO.findAll();
        List<Invigilator> allInvigs = invigilatorDAO.findAll();
        List<ExamAssignment> allAssignments = new ArrayList<>(examDAO.findAllAssignments().values());
        int enrolledCount = studentDAO.findBySubject(exam.getSubjectCode()).size();

        Set<Integer> busyRoomIds = new HashSet<>();
        Set<Integer> busyInvigIds = new HashSet<>();
        for (ExamAssignment ea : allAssignments) {
            if (ea.getExam().getExamId() == exam.getExamId()) continue;
            if (exam.overlapsWith(ea.getExam())) {
                for (Room r : ea.getRooms()) busyRoomIds.add(r.getRoomId());
                for (Invigilator inv : ea.getInvigilators().values()) {
                    if (inv != null) busyInvigIds.add(inv.getInvigilatorId());
                }
            }
        }

        List<Room> freeRooms = new ArrayList<>();
        List<Room> busyRooms = new ArrayList<>();
        for (Room r : allRooms) {
            if (busyRoomIds.contains(r.getRoomId())) busyRooms.add(r);
            else freeRooms.add(r);
        }

        List<Invigilator> freeInvigs = new ArrayList<>();
        List<Invigilator> busyInvigs = new ArrayList<>();
        for (Invigilator inv : allInvigs) {
            if (busyInvigIds.contains(inv.getInvigilatorId())) busyInvigs.add(inv);
            else freeInvigs.add(inv);
        }

        return new AvailabilitySnapshot(freeRooms, busyRooms, freeInvigs, busyInvigs, enrolledCount);
    }

    public Result allocateExam(int examId) {
        return allocateExam(examId, null, null);
    }

    public Result allocateExam(int examId, List<Room> manualRooms, Map<Room, Invigilator> manualInvigilators) {
        ExamAssignment existingSelf = examDAO.findAssignmentByExamId(examId)
            .orElseThrow(() -> new ValidationException("Exam #" + examId + " not found"));
        Exam exam = existingSelf.getExam();
        if (!exam.isScheduled()) {
            throw new ValidationException("Exam #" + examId + " (" + exam.getSubjectCode()
                + ") is unscheduled. Assign a date and time first.");
        }

        List<Student> students = studentDAO.findBySubject(exam.getSubjectCode());
        if (students.isEmpty()) {
            throw new ValidationException("No students are enrolled for subject " + exam.getSubjectCode());
        }

        AvailabilitySnapshot availability = getAvailabilityForExam(exam);

        List<Room> chosenRooms;
        if (manualRooms != null && !manualRooms.isEmpty()) {
            chosenRooms = manualRooms;
        } else if (!existingSelf.getRooms().isEmpty()) {
            // Re-verify existing assigned rooms are free & sufficient
            Set<Integer> freeIds = new HashSet<>();
            for (Room r : availability.freeRooms) freeIds.add(r.getRoomId());
            int cap = 0;
            boolean allFree = true;
            for (Room r : existingSelf.getRooms()) {
                if (!freeIds.contains(r.getRoomId())) allFree = false;
                cap += r.capacity();
            }
            if (allFree && cap >= students.size()) {
                chosenRooms = existingSelf.getRooms();
            } else {
                chosenRooms = scheduler.packRooms(availability.freeRooms, students.size());
            }
        } else {
            chosenRooms = scheduler.packRooms(availability.freeRooms, students.size());
        }

        int totalCap = 0;
        for (Room r : chosenRooms) totalCap += r.capacity();
        if (chosenRooms.isEmpty() || totalCap < students.size()) {
            throw new AllocationException("Insufficient free room capacity for " + exam.getSubjectCode()
                + " (" + exam.getFormattedTimeRange() + "): need " + students.size()
                + " seats, available " + totalCap + " seat(s).");
        }

        Map<Room, Invigilator> chosenInvigs = new LinkedHashMap<>();
        if (manualInvigilators != null && !manualInvigilators.isEmpty()) {
            chosenInvigs.putAll(manualInvigilators);
        } else {
            Set<Integer> freeInvIds = new HashSet<>();
            for (Invigilator inv : availability.freeInvigilators) freeInvIds.add(inv.getInvigilatorId());
            Set<Integer> usedInvIds = new HashSet<>();

            for (Room r : chosenRooms) {
                Invigilator prev = existingSelf.getInvigilators().get(r);
                if (prev != null && freeInvIds.contains(prev.getInvigilatorId()) && usedInvIds.add(prev.getInvigilatorId())) {
                    chosenInvigs.put(r, prev);
                }
            }
            for (Room r : chosenRooms) {
                if (chosenInvigs.containsKey(r)) continue;
                Invigilator pick = null;
                for (Invigilator candidate : availability.freeInvigilators) {
                    if (usedInvIds.add(candidate.getInvigilatorId())) {
                        pick = candidate;
                        break;
                    }
                }
                if (pick == null) {
                    throw new AllocationException("Insufficient free invigilators for " + exam.getSubjectCode()
                        + " (" + exam.getFormattedTimeRange() + "): need " + chosenRooms.size()
                        + ", only " + availability.freeInvigilators.size() + " available.");
                }
                chosenInvigs.put(r, pick);
            }
        }

        List<ExamAssignment> allAssignments = new ArrayList<>(examDAO.findAllAssignments().values());
        List<String> scheduleErrors = checker.validateCandidatePlacement(
            exam, chosenRooms, chosenInvigs, allAssignments, studentDAO.findAll()
        );
        if (!scheduleErrors.isEmpty()) {
            throw new AllocationException("Allocation rejected due to conflict:\n- "
                + String.join("\n- ", scheduleErrors));
        }

        List<Allocation> raw = algorithm.allocate(exam.getExamDate(), exam.getSlot(), students, chosenRooms);
        List<Allocation> tagged = new ArrayList<>(raw.size());
        for (Allocation a : raw) {
            tagged.add(new Allocation(exam.getExamId(), exam.getExamDate(), exam.getSlot(), a.getStudent(), a.getSeat()));
        }

        List<String> seatErrors = checker.findErrors(tagged);
        if (!seatErrors.isEmpty()) {
            throw new AllocationException("Seat allocation rejected: " + seatErrors);
        }
        List<String> warnings = checker.findWarnings(tagged);
        allocationDAO.saveExamAllocation(exam, chosenRooms, chosenInvigs, tagged);
        return new Result(tagged, warnings, chosenInvigs);
    }

    public List<Result> allocateAllOnDate(LocalDate date) {
        List<Exam> exams = examDAO.findByDate(date);
        if (exams.isEmpty()) {
            throw new ValidationException("No exams scheduled on " + date);
        }
        List<Result> results = new ArrayList<>();
        for (Exam e : exams) {
            if (e.isScheduled()) {
                results.add(allocateExam(e.getExamId()));
            }
        }
        return results;
    }

    public void clearExamAllocation(int examId) {
        allocationDAO.deleteExamAllocation(examId);
    }
}
