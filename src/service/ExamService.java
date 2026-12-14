package service;

import allocation.ExamScheduler;
import dao.AllocationDAO;
import dao.ExamDAO;
import dao.InvigilatorDAO;
import dao.RoomDAO;
import dao.StudentDAO;
import dao.SubjectConfigDAO;
import exception.ValidationException;
import model.Allocation;
import model.Exam;
import model.ExamAssignment;
import model.ExamStatus;
import model.Invigilator;
import model.Room;
import model.Student;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ExamService {
    public static final List<String> SLOTS = List.of("MORNING", "AFTERNOON", "EVENING");
    private static final DateTimeFormatter FLEX_TIME = DateTimeFormatter.ofPattern("H:mm");

    public static final class ProposalResult {
        public final ExamScheduler.SchedulePlan plan;
        public final List<String> verificationErrors;

        public ProposalResult(ExamScheduler.SchedulePlan plan, List<String> verificationErrors) {
            this.plan = plan;
            this.verificationErrors = verificationErrors;
        }
    }

    private final ExamDAO dao = new ExamDAO();
    private final SubjectConfigDAO subjectConfigDAO = new SubjectConfigDAO();
    private final StudentDAO studentDAO = new StudentDAO();
    private final RoomDAO roomDAO = new RoomDAO();
    private final InvigilatorDAO invigilatorDAO = new InvigilatorDAO();
    private final AllocationDAO allocationDAO = new AllocationDAO();
    private final ConflictChecker conflictChecker = new ConflictChecker();
    private final ExamScheduler scheduler = new ExamScheduler();

    public static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text == null ? "" : text.trim());
        } catch (DateTimeParseException e) {
            throw new ValidationException("Date must look like 2026-12-10 (yyyy-MM-dd)");
        }
    }

    public static LocalTime parseTime(String text) {
        try {
            return LocalTime.parse(text == null ? "" : text.trim(), FLEX_TIME);
        } catch (DateTimeParseException e) {
            throw new ValidationException("Time must look like 09:00 or 14:30 (24-hour HH:mm)");
        }
    }

    public static String checkSlot(String slot) {
        if (slot == null || !SLOTS.contains(slot)) {
            throw new ValidationException("Slot must be one of " + SLOTS);
        }
        return slot;
    }

    public void add(String subject, String dateText, String slot) {
        if (subject == null || subject.isBlank()) throw new ValidationException("Subject cannot be empty");
        String code = subject.trim().toUpperCase();
        LocalDate date = parseDate(dateText);
        checkSlot(slot);
        int duration = subjectConfigDAO.findByCode(code).map(c -> c.getDurationMinutes()).orElse(180);
        subjectConfigDAO.ensureExists(code, duration);
        LocalTime start = Exam.inferDefaultStartTime(slot);
        LocalTime end = Exam.calculateEndTime(start, duration);
        dao.insert(new Exam(0, code, date, slot, start, end, duration, 0, ExamStatus.DRAFT, ""));
    }

    public Exam addIntervalExam(String subject, String dateText, String startTimeText,
                                int hours, int minutes, int bufferMinutes,
                                ExamStatus status, String notes) {
        if (subject == null || subject.isBlank()) throw new ValidationException("Subject cannot be empty");
        String code = subject.trim().toUpperCase();
        LocalDate date = parseDate(dateText);
        LocalTime start = parseTime(startTimeText);
        int durationMinutes = validateDuration(hours, minutes);
        if (bufferMinutes < 0 || bufferMinutes > 180) {
            throw new ValidationException("Buffer minutes must be between 0 and 180");
        }
        LocalTime end = Exam.calculateEndTime(start, durationMinutes);
        subjectConfigDAO.ensureExists(code, durationMinutes);

        Exam candidate = new Exam(
            0, code, date, Exam.formatSlotLabel(start, end),
            start, end, durationMinutes, bufferMinutes,
            status == null ? ExamStatus.DRAFT : status, notes
        );

        List<ExamAssignment> existing = new ArrayList<>(dao.findAllAssignments().values());
        List<Student> students = studentDAO.findAll();
        List<String> conflicts = conflictChecker.validateCandidatePlacement(
            candidate, Collections.emptyList(), Collections.emptyMap(), existing, students
        );
        if (!conflicts.isEmpty()) {
            throw new ValidationException("Schedule conflict detected:\n- " + String.join("\n- ", conflicts));
        }

        int id = dao.insert(candidate);
        return dao.findById(id).orElse(candidate);
    }

    public void updateIntervalExam(int examId, String subject, String dateText, String startTimeText,
                                   int hours, int minutes, int bufferMinutes,
                                   ExamStatus status, String notes) {
        if (subject == null || subject.isBlank()) throw new ValidationException("Subject cannot be empty");
        Exam current = dao.findById(examId)
            .orElseThrow(() -> new ValidationException("Exam #" + examId + " no longer exists"));
        String code = subject.trim().toUpperCase();
        LocalDate date = parseDate(dateText);
        LocalTime start = parseTime(startTimeText);
        int durationMinutes = validateDuration(hours, minutes);
        if (bufferMinutes < 0 || bufferMinutes > 180) {
            throw new ValidationException("Buffer minutes must be between 0 and 180");
        }
        LocalTime end = Exam.calculateEndTime(start, durationMinutes);

        Exam updated = new Exam(
            examId, code, date, Exam.formatSlotLabel(start, end),
            start, end, durationMinutes, bufferMinutes,
            status == null ? current.getStatus() : status, notes
        );

        Map<Integer, ExamAssignment> allAssignments = dao.findAllAssignments();
        ExamAssignment existingSelf = allAssignments.get(examId);
        List<Room> keptRooms = existingSelf != null ? existingSelf.getRooms() : Collections.emptyList();
        Map<Room, Invigilator> keptInvigs = existingSelf != null ? existingSelf.getInvigilators() : Collections.emptyMap();

        boolean timeOrSubjectChanged = !code.equals(current.getSubjectCode())
            || !date.equals(current.getExamDate())
            || !start.equals(current.getStartTime())
            || !end.equals(current.getEndTime())
            || bufferMinutes != current.getBufferMinutes();

        List<String> conflicts = conflictChecker.validateCandidatePlacement(
            updated,
            timeOrSubjectChanged ? Collections.emptyList() : keptRooms,
            timeOrSubjectChanged ? Collections.emptyMap() : keptInvigs,
            new ArrayList<>(allAssignments.values()),
            studentDAO.findAll()
        );
        if (!conflicts.isEmpty()) {
            throw new ValidationException("Cannot update exam due to conflict:\n- " + String.join("\n- ", conflicts));
        }

        dao.update(updated);
        if (timeOrSubjectChanged) {
            allocationDAO.deleteExamAllocation(examId);
        }
    }

    public void approveExam(int examId) {
        ExamAssignment target = dao.findAssignmentByExamId(examId)
            .orElseThrow(() -> new ValidationException("Exam #" + examId + " not found"));
        if (!target.getExam().isScheduled()) {
            throw new ValidationException("Exam must have a valid date, start time, and duration before approving.");
        }
        List<ExamAssignment> all = new ArrayList<>(dao.findAllAssignments().values());
        List<String> errors = conflictChecker.validateCandidatePlacement(
            target.getExam(), target.getRooms(), target.getInvigilators(), all, studentDAO.findAll()
        );
        if (!errors.isEmpty()) {
            throw new ValidationException("Cannot approve due to schedule conflicts:\n- " + String.join("\n- ", errors));
        }
        dao.updateStatus(examId, ExamStatus.APPROVED, target.getExam().getScheduleNotes());
    }

    public int approveAllProposed() {
        List<ExamAssignment> all = new ArrayList<>(dao.findAllAssignments().values());
        List<Student> students = studentDAO.findAll();
        List<String> errors = new ArrayList<>();
        for (ExamAssignment ea : all) {
            if (ea.getExam().getStatus() == ExamStatus.PROPOSED && ea.getExam().isScheduled()) {
                for (String err : conflictChecker.validateCandidatePlacement(
                        ea.getExam(), ea.getRooms(), ea.getInvigilators(), all, students)) {
                    if (!errors.contains(err)) errors.add(err);
                }
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationException("Cannot approve schedule due to conflicts:\n- " + String.join("\n- ", errors));
        }
        int count = 0;
        for (ExamAssignment ea : all) {
            if (ea.getExam().getStatus() == ExamStatus.PROPOSED && ea.getExam().isScheduled()) {
                dao.updateStatus(ea.getExam().getExamId(), ExamStatus.APPROVED, ea.getExam().getScheduleNotes());
                count++;
            }
        }
        return count;
    }

    public ProposalResult generateProposal(ExamScheduler.ScheduleConfig config, List<Exam> targetExams) {
        if (targetExams == null || targetExams.isEmpty()) {
            throw new ValidationException("Select at least one subject or exam to schedule.");
        }
        Map<Integer, ExamAssignment> allExisting = dao.findAllAssignments();
        Set<Integer> targetIds = new HashSet<>();
        for (Exam e : targetExams) {
            if (e.getExamId() > 0) targetIds.add(e.getExamId());
        }

        List<ExamAssignment> lockedExternal = new ArrayList<>();
        for (ExamAssignment ea : allExisting.values()) {
            if (!targetIds.contains(ea.getExam().getExamId())) {
                lockedExternal.add(ea);
            } else if (config.respectApprovedExams && ea.getExam().getStatus() == ExamStatus.APPROVED && ea.getExam().isScheduled()) {
                lockedExternal.add(ea);
            }
        }

        List<Student> students = studentDAO.findAll();
        List<Room> rooms = roomDAO.findAll();
        List<Invigilator> invigilators = invigilatorDAO.findAll();

        ExamScheduler.SchedulePlan plan = scheduler.schedule(
            config, targetExams, lockedExternal, students, rooms, invigilators
        );

        // Independently verify all scheduled items against each other and against locked external exams
        List<ExamAssignment> proposedBoard = new ArrayList<>();
        Map<Integer, List<Allocation>> allocMap = new HashMap<>();
        for (ExamScheduler.ScheduledItem item : plan.scheduled) {
            proposedBoard.add(item.toAssignment());
            if (item.exam.getExamId() > 0) {
                allocMap.put(item.exam.getExamId(), item.allocations);
            }
        }
        List<String> verificationErrors = conflictChecker.findScheduleErrors(proposedBoard, students, allocMap);
        for (ExamScheduler.ScheduledItem item : plan.scheduled) {
            List<String> extErrors = conflictChecker.validateCandidatePlacement(
                item.exam, item.rooms, item.invigilators, lockedExternal, students
            );
            for (String err : extErrors) {
                if (!verificationErrors.contains(err)) verificationErrors.add(err);
            }
        }
        return new ProposalResult(plan, verificationErrors);
    }

    public List<Exam> commitProposal(ExamScheduler.SchedulePlan plan, ExamStatus targetStatus, boolean saveSeatAllocations) {
        if (plan == null) throw new ValidationException("No schedule proposal to save.");
        List<Student> students = studentDAO.findAll();
        List<ExamAssignment> proposedBoard = new ArrayList<>();
        Map<Integer, List<Allocation>> allocMap = new HashMap<>();
        Set<Integer> batchIds = new HashSet<>();
        for (ExamScheduler.ScheduledItem item : plan.scheduled) {
            proposedBoard.add(item.toAssignment());
            if (item.exam.getExamId() > 0) {
                batchIds.add(item.exam.getExamId());
                allocMap.put(item.exam.getExamId(), item.allocations);
            }
        }
        List<String> errors = conflictChecker.findScheduleErrors(proposedBoard, students, allocMap);
        List<ExamAssignment> external = new ArrayList<>();
        for (ExamAssignment ea : dao.findAllAssignments().values()) {
            if (!batchIds.contains(ea.getExam().getExamId())) external.add(ea);
        }
        for (ExamScheduler.ScheduledItem item : plan.scheduled) {
            errors.addAll(conflictChecker.validateCandidatePlacement(
                item.exam, item.rooms, item.invigilators, external, students
            ));
        }
        if (!errors.isEmpty()) {
            throw new ValidationException("Cannot commit schedule due to conflicts:\n- "
                + String.join("\n- ", errors));
        }

        List<ExamDAO.ExamPersistenceItem> items = new ArrayList<>();
        for (ExamScheduler.ScheduledItem item : plan.scheduled) {
            Exam e = item.exam;
            ExamStatus finalStatus = (e.getStatus() == ExamStatus.APPROVED && targetStatus != ExamStatus.APPROVED)
                ? ExamStatus.APPROVED
                : (targetStatus == null ? ExamStatus.PROPOSED : targetStatus);
            Exam finalExam = e.withStatus(finalStatus, e.getScheduleNotes());
            items.add(new ExamDAO.ExamPersistenceItem(
                finalExam,
                item.rooms,
                item.invigilators,
                saveSeatAllocations ? item.allocations : Collections.emptyList()
            ));
        }
        for (ExamScheduler.UnscheduledItem failed : plan.unscheduled) {
            items.add(new ExamDAO.ExamPersistenceItem(
                failed.exam,
                Collections.emptyList(),
                Collections.emptyMap(),
                Collections.emptyList()
            ));
        }
        return dao.saveScheduleBatch(items);
    }

    public static int validateDuration(int hours, int minutes) {
        if (hours < 0 || hours > 12 || minutes < 0 || minutes >= 60) {
            throw new ValidationException("Duration hours must be 0-12 and minutes 0-59");
        }
        int total = hours * 60 + minutes;
        if (total < 15 || total > 720) {
            throw new ValidationException("Exam duration must be between 15 minutes and 12 hours");
        }
        return total;
    }

    public void delete(int examId) { dao.delete(examId); }
    public List<Exam> list() { return dao.findAll(); }
    public List<ExamAssignment> listAssignments() { return new ArrayList<>(dao.findAllAssignments().values()); }
    public List<Exam> listByDate(LocalDate date) { return dao.findByDate(date); }
}
