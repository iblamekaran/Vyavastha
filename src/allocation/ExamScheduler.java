package allocation;

import model.Allocation;
import model.Exam;
import model.ExamAssignment;
import model.ExamStatus;
import model.Invigilator;
import model.Room;
import model.Student;
import model.SubjectConfig;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Pure in-memory time-interval examination scheduler.
 * Assigns variable-duration exams to conflict-free time intervals, rooms,
 * invigilators, and desk seats without requiring database or UI dependencies.
 */
public class ExamScheduler {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public static final class ScheduleConfig {
        public final LocalDate startDate;
        public final int maxDays;
        public final LocalTime dayStart;
        public final LocalTime dayEnd;
        public final LocalTime breakStart;
        public final LocalTime breakEnd;
        public final int bufferMinutes;
        public final int slotStepMinutes;
        public final boolean respectApprovedExams;

        public ScheduleConfig(LocalDate startDate, int maxDays, LocalTime dayStart, LocalTime dayEnd,
                              LocalTime breakStart, LocalTime breakEnd, int bufferMinutes,
                              int slotStepMinutes, boolean respectApprovedExams) {
            this.startDate = startDate;
            this.maxDays = Math.max(1, maxDays);
            this.dayStart = dayStart != null ? dayStart : LocalTime.of(9, 0);
            this.dayEnd = dayEnd != null ? dayEnd : LocalTime.of(17, 0);
            this.breakStart = breakStart;
            this.breakEnd = breakEnd;
            this.bufferMinutes = Math.max(0, bufferMinutes);
            this.slotStepMinutes = Math.max(5, slotStepMinutes);
            this.respectApprovedExams = respectApprovedExams;
        }
    }

    public static final class ScheduledItem {
        public final Exam exam;
        public final List<Room> rooms;
        public final Map<Room, Invigilator> invigilators;
        public final List<Allocation> allocations;
        public final List<String> warnings;

        public ScheduledItem(Exam exam, List<Room> rooms, Map<Room, Invigilator> invigilators,
                             List<Allocation> allocations, List<String> warnings) {
            this.exam = exam;
            this.rooms = Collections.unmodifiableList(new ArrayList<>(rooms));
            this.invigilators = Collections.unmodifiableMap(new LinkedHashMap<>(invigilators));
            this.allocations = Collections.unmodifiableList(new ArrayList<>(allocations));
            this.warnings = Collections.unmodifiableList(new ArrayList<>(warnings));
        }

        public ExamAssignment toAssignment() {
            return new ExamAssignment(exam, rooms, invigilators);
        }
    }

    public static final class UnscheduledItem {
        public final Exam exam;
        public final List<String> reasons;

        public UnscheduledItem(Exam exam, List<String> reasons) {
            this.exam = exam;
            this.reasons = Collections.unmodifiableList(new ArrayList<>(reasons));
        }
    }

    public static final class SchedulePlan {
        public final List<ScheduledItem> scheduled;
        public final List<UnscheduledItem> unscheduled;
        public final List<String> notes;

        public SchedulePlan(List<ScheduledItem> scheduled, List<UnscheduledItem> unscheduled, List<String> notes) {
            this.scheduled = Collections.unmodifiableList(new ArrayList<>(scheduled));
            this.unscheduled = Collections.unmodifiableList(new ArrayList<>(unscheduled));
            this.notes = Collections.unmodifiableList(new ArrayList<>(notes));
        }
    }

    private final SeatingAlgorithm seatingAlgorithm = new SeatingAlgorithm();

    public SchedulePlan schedule(ScheduleConfig config,
                                 List<Exam> examsToSchedule,
                                 List<ExamAssignment> lockedExternalAssignments,
                                 List<Student> allStudents,
                                 List<Room> allRooms,
                                 List<Invigilator> allInvigilators) {
        List<String> globalNotes = new ArrayList<>();
        if (config == null || config.startDate == null) {
            throw new IllegalArgumentException("Schedule start date is required");
        }
        if (!config.dayStart.isBefore(config.dayEnd)) {
            throw new IllegalArgumentException("Daily start time must be earlier than daily end time");
        }
        if (config.breakStart != null && config.breakEnd != null && !config.breakStart.isBefore(config.breakEnd)) {
            throw new IllegalArgumentException("Break start time must be earlier than break end time");
        }

        // Index students per subject
        Map<String, List<Student>> studentsBySubject = new HashMap<>();
        Map<String, Set<Integer>> rollSetsBySubject = new HashMap<>();
        for (Student s : allStudents) {
            Set<String> subs = new LinkedHashSet<>(s.getEnrolledSubjects());
            if (!s.getSubjectCode().isEmpty()) subs.add(s.getSubjectCode());
            for (String code : subs) {
                studentsBySubject.computeIfAbsent(code, k -> new ArrayList<>())
                    .add(new Student(s.getRollNo(), s.getName(), code, s.getEnrolledSubjects()));
                rollSetsBySubject.computeIfAbsent(code, k -> new HashSet<>()).add(s.getRollNo());
            }
        }
        for (List<Student> list : studentsBySubject.values()) {
            list.sort(Comparator.comparingInt(Student::getRollNo));
        }

        // Track active placements on the board (locked externals + placed batch exams)
        List<ExamAssignment> activeBoard = new ArrayList<>();
        if (lockedExternalAssignments != null) {
            for (ExamAssignment ext : lockedExternalAssignments) {
                if (ext.getExam().isScheduled()) {
                    activeBoard.add(ext);
                }
            }
        }

        Map<Integer, Integer> invigilatorDutyCount = new HashMap<>();
        for (Invigilator inv : allInvigilators) {
            invigilatorDutyCount.put(inv.getInvigilatorId(), 0);
        }
        for (ExamAssignment ext : activeBoard) {
            for (Invigilator inv : ext.getInvigilators().values()) {
                invigilatorDutyCount.merge(inv.getInvigilatorId(), 1, Integer::sum);
            }
        }

        List<Exam> lockedExamsInBatch = new ArrayList<>();
        List<Exam> flexibleExams = new ArrayList<>();
        for (Exam e : examsToSchedule) {
            if (config.respectApprovedExams && e.getStatus() == ExamStatus.APPROVED && e.isScheduled()) {
                lockedExamsInBatch.add(e);
            } else {
                flexibleExams.add(e);
            }
        }

        List<ScheduledItem> scheduledItems = new ArrayList<>();
        List<UnscheduledItem> unscheduledItems = new ArrayList<>();

        // Handle locked APPROVED exams first (preserve time; verify/assign rooms if needed)
        Map<Integer, ExamAssignment> externalById = new HashMap<>();
        if (lockedExternalAssignments != null) {
            for (ExamAssignment ea : lockedExternalAssignments) {
                externalById.put(ea.getExam().getExamId(), ea);
            }
        }

        for (Exam locked : lockedExamsInBatch) {
            ExamAssignment existing = externalById.get(locked.getExamId());
            List<Student> cohort = studentsBySubject.getOrDefault(locked.getSubjectCode(), Collections.emptyList());
            if (existing != null && !existing.getRooms().isEmpty()
                && existing.totalAssignedCapacity() >= cohort.size()
                && existing.getInvigilators().size() >= existing.getRooms().size()) {
                List<Allocation> allocs = allocateSeatsForExam(locked, cohort, existing.getRooms());
                ScheduledItem item = new ScheduledItem(
                    locked, existing.getRooms(), existing.getInvigilators(), allocs,
                    Collections.singletonList("Approved schedule preserved.")
                );
                scheduledItems.add(item);
                if (!containsExam(activeBoard, locked.getExamId())) {
                    activeBoard.add(item.toAssignment());
                }
            } else {
                PlacementAttempt attempt = tryPlaceAt(
                    locked, locked.getExamDate(), locked.getStartTime(), locked.getBufferMinutes(),
                    activeBoard, cohort, rollSetsBySubject, allRooms, allInvigilators, invigilatorDutyCount,
                    false
                );
                if (attempt.success) {
                    Exam updated = locked.withStatus(ExamStatus.APPROVED, "Approved slot with assigned rooms");
                    List<Allocation> allocs = allocateSeatsForExam(updated, cohort, attempt.rooms);
                    ScheduledItem item = new ScheduledItem(
                        updated, attempt.rooms, attempt.invigilators, allocs, attempt.notes
                    );
                    scheduledItems.add(item);
                    activeBoard.add(item.toAssignment());
                    for (Invigilator inv : attempt.invigilators.values()) {
                        invigilatorDutyCount.merge(inv.getInvigilatorId(), 1, Integer::sum);
                    }
                } else {
                    Exam failed = locked.withStatus(ExamStatus.UNSCHEDULED, String.join("; ", attempt.failureReasons));
                    unscheduledItems.add(new UnscheduledItem(failed, attempt.failureReasons));
                }
            }
        }

        // Order flexible exams Most-Constrained-First:
        // 1. Duration descending (long unbroken blocks placed before short 1h exams fragment the timeline)
        // 2. Conflict degree with other flexible exams
        // 3. Enrolled student count descending
        // 4. Subject code ascending
        Map<String, Integer> conflictDegree = computeConflictDegrees(flexibleExams, rollSetsBySubject);
        List<Exam> ordered = new ArrayList<>(flexibleExams);
        ordered.sort((a, b) -> {
            int durCmp = Integer.compare(b.getDurationMinutes(), a.getDurationMinutes());
            if (durCmp != 0) return durCmp;
            int degCmp = Integer.compare(
                conflictDegree.getOrDefault(b.getSubjectCode(), 0),
                conflictDegree.getOrDefault(a.getSubjectCode(), 0)
            );
            if (degCmp != 0) return degCmp;
            int sizeCmp = Integer.compare(
                studentsBySubject.getOrDefault(b.getSubjectCode(), Collections.emptyList()).size(),
                studentsBySubject.getOrDefault(a.getSubjectCode(), Collections.emptyList()).size()
            );
            if (sizeCmp != 0) return sizeCmp;
            return a.getSubjectCode().compareTo(b.getSubjectCode());
        });

        List<LocalDate> dates = new ArrayList<>();
        for (int i = 0; i < config.maxDays; i++) {
            dates.add(config.startDate.plusDays(i));
        }

        for (Exam exam : ordered) {
            List<Student> cohort = studentsBySubject.getOrDefault(exam.getSubjectCode(), Collections.emptyList());
            List<String> structuralErrors = checkStructuralFeasibility(config, exam, cohort, allRooms, allInvigilators);
            if (!structuralErrors.isEmpty()) {
                Exam failed = new Exam(
                    exam.getExamId(), exam.getSubjectCode(), null, "UNSCHEDULED",
                    null, null, exam.getDurationMinutes(), config.bufferMinutes,
                    ExamStatus.UNSCHEDULED, String.join(" | ", structuralErrors)
                );
                unscheduledItems.add(new UnscheduledItem(failed, structuralErrors));
                continue;
            }

            List<String> aggregatedFailures = new ArrayList<>();
            Set<String> seenFailureMessages = new LinkedHashSet<>();
            ScheduledItem placedItem = null;

            outer:
            for (LocalDate date : dates) {
                TreeSet<LocalTime> candidateStarts = buildCandidateStartTimes(config, date, exam.getDurationMinutes(), activeBoard);
                for (LocalTime start : candidateStarts) {
                    PlacementAttempt attempt = tryPlaceAt(
                        exam, date, start, config.bufferMinutes,
                        activeBoard, cohort, rollSetsBySubject, allRooms, allInvigilators, invigilatorDutyCount,
                        true
                    );
                    if (attempt.success) {
                        LocalTime end = Exam.calculateEndTime(start, exam.getDurationMinutes());
                        String note = buildPlacementNote(cohort.size(), attempt.rooms, config.bufferMinutes);
                        Exam proposed = new Exam(
                            exam.getExamId(),
                            exam.getSubjectCode(),
                            date,
                            Exam.formatSlotLabel(start, end),
                            start,
                            end,
                            exam.getDurationMinutes(),
                            config.bufferMinutes,
                            ExamStatus.PROPOSED,
                            note
                        );
                        List<Allocation> allocs = allocateSeatsForExam(proposed, cohort, attempt.rooms);
                        placedItem = new ScheduledItem(proposed, attempt.rooms, attempt.invigilators, allocs, attempt.notes);
                        activeBoard.add(placedItem.toAssignment());
                        for (Invigilator inv : attempt.invigilators.values()) {
                            invigilatorDutyCount.merge(inv.getInvigilatorId(), 1, Integer::sum);
                        }
                        break outer;
                    } else {
                        for (String reason : attempt.failureReasons) {
                            String tagged = date + " " + start.format(TIME_FMT) + ": " + reason;
                            if (seenFailureMessages.size() < 6 && seenFailureMessages.add(tagged)) {
                                aggregatedFailures.add(tagged);
                            }
                        }
                    }
                }
            }

            if (placedItem != null) {
                scheduledItems.add(placedItem);
            } else {
                if (aggregatedFailures.isEmpty()) {
                    aggregatedFailures.add("No candidate time slot within " + config.dayStart.format(TIME_FMT)
                        + "-" + config.dayEnd.format(TIME_FMT) + " fit duration "
                        + SubjectConfig.formatDuration(exam.getDurationMinutes()) + ".");
                }
                Exam failed = new Exam(
                    exam.getExamId(),
                    exam.getSubjectCode(),
                    null,
                    "UNSCHEDULED",
                    null,
                    null,
                    exam.getDurationMinutes(),
                    config.bufferMinutes,
                    ExamStatus.UNSCHEDULED,
                    String.join(" | ", aggregatedFailures)
                );
                unscheduledItems.add(new UnscheduledItem(failed, aggregatedFailures));
            }
        }

        if (!unscheduledItems.isEmpty()) {
            globalNotes.add(unscheduledItems.size() + " exam(s) could not be scheduled due to resource or student conflicts.");
        }
        return new SchedulePlan(scheduledItems, unscheduledItems, globalNotes);
    }

    private boolean containsExam(List<ExamAssignment> board, int examId) {
        if (examId <= 0) return false;
        for (ExamAssignment ea : board) {
            if (ea.getExam().getExamId() == examId) return true;
        }
        return false;
    }

    private Map<String, Integer> computeConflictDegrees(List<Exam> exams, Map<String, Set<Integer>> rollSets) {
        Map<String, Integer> degrees = new HashMap<>();
        for (int i = 0; i < exams.size(); i++) {
            String subA = exams.get(i).getSubjectCode();
            Set<Integer> rollsA = rollSets.getOrDefault(subA, Collections.emptySet());
            int count = 0;
            for (int j = 0; j < exams.size(); j++) {
                if (i == j) continue;
                String subB = exams.get(j).getSubjectCode();
                if (subA.equals(subB)) {
                    count++;
                    continue;
                }
                Set<Integer> rollsB = rollSets.getOrDefault(subB, Collections.emptySet());
                for (Integer r : rollsA) {
                    if (rollsB.contains(r)) {
                        count++;
                        break;
                    }
                }
            }
            degrees.put(subA, count);
        }
        return degrees;
    }

    private List<String> checkStructuralFeasibility(ScheduleConfig config, Exam exam,
                                                    List<Student> cohort, List<Room> allRooms,
                                                    List<Invigilator> allInvigilators) {
        List<String> errors = new ArrayList<>();
        int dur = exam.getDurationMinutes();
        if (dur < 15 || dur > 720) {
            errors.add("Invalid duration (" + dur + " min). Must be between 15 and 720 minutes.");
            return errors;
        }

        int maxContinuousWindow = longestContinuousDailyWindowMinutes(config);
        if (dur > maxContinuousWindow) {
            errors.add("Exam duration (" + SubjectConfig.formatDuration(dur)
                + ") exceeds longest uninterrupted daily window ("
                + SubjectConfig.formatDuration(maxContinuousWindow) + ").");
        }

        if (allRooms.isEmpty()) {
            errors.add("No examination rooms are configured.");
            return errors;
        }

        int totalCap = 0;
        for (Room r : allRooms) totalCap += r.capacity();
        if (cohort.size() > totalCap) {
            errors.add("Enrolled students (" + cohort.size() + ") exceed total capacity of all rooms ("
                + totalCap + " seats).");
        }

        int minRoomsNeeded = minimumRoomsRequired(allRooms, cohort.size());
        if (allInvigilators.size() < minRoomsNeeded) {
            errors.add("Subject needs at least " + minRoomsNeeded + " room(s) for " + cohort.size()
                + " students, but only " + allInvigilators.size() + " invigilator(s) exist.");
        }
        return errors;
    }

    private int longestContinuousDailyWindowMinutes(ScheduleConfig config) {
        int startMin = config.dayStart.toSecondOfDay() / 60;
        int endMin = config.dayEnd.toSecondOfDay() / 60;
        if (config.breakStart == null || config.breakEnd == null) {
            return Math.max(0, endMin - startMin);
        }
        int bStart = config.breakStart.toSecondOfDay() / 60;
        int bEnd = config.breakEnd.toSecondOfDay() / 60;
        if (bEnd <= startMin || bStart >= endMin) {
            return Math.max(0, endMin - startMin);
        }
        int beforeBreak = Math.max(0, Math.min(bStart, endMin) - startMin);
        int afterBreak = Math.max(0, endMin - Math.max(bEnd, startMin));
        return Math.max(beforeBreak, afterBreak);
    }

    private int minimumRoomsRequired(List<Room> allRooms, int studentCount) {
        if (studentCount <= 0) return 1;
        List<Room> desc = new ArrayList<>(allRooms);
        desc.sort(Comparator.comparingInt(Room::capacity).reversed());
        int cap = 0;
        int count = 0;
        for (Room r : desc) {
            cap += r.capacity();
            count++;
            if (cap >= studentCount) return count;
        }
        return desc.size();
    }

    private TreeSet<LocalTime> buildCandidateStartTimes(ScheduleConfig config, LocalDate date,
                                                        int durationMinutes, List<ExamAssignment> activeBoard) {
        TreeSet<LocalTime> candidates = new TreeSet<>();
        int startMin = config.dayStart.toSecondOfDay() / 60;
        int endMin = config.dayEnd.toSecondOfDay() / 60;
        int latestStartMin = endMin - durationMinutes;

        for (int m = startMin; m <= latestStartMin; m += config.slotStepMinutes) {
            addIfOutsideBreak(candidates, LocalTime.ofSecondOfDay(m * 60L), durationMinutes, config);
        }
        if (config.breakEnd != null) {
            int bEndMin = config.breakEnd.toSecondOfDay() / 60;
            if (bEndMin >= startMin && bEndMin <= latestStartMin) {
                addIfOutsideBreak(candidates, config.breakEnd, durationMinutes, config);
            }
        }
        for (ExamAssignment ea : activeBoard) {
            Exam placed = ea.getExam();
            if (!date.equals(placed.getExamDate()) || placed.getEndTime() == null) continue;
            LocalTime afterPlaced = placed.getEffectiveEndTime();
            int afterMin = afterPlaced.toSecondOfDay() / 60;
            if (afterMin >= startMin && afterMin <= latestStartMin) {
                addIfOutsideBreak(candidates, afterPlaced, durationMinutes, config);
            }
        }
        return candidates;
    }

    private void addIfOutsideBreak(TreeSet<LocalTime> candidates, LocalTime start,
                                   int durationMinutes, ScheduleConfig config) {
        LocalTime end = start.plusMinutes(durationMinutes);
        if (end.isAfter(config.dayEnd)) return;
        if (config.breakStart != null && config.breakEnd != null
            && Exam.intervalsOverlap(start, end, 0, config.breakStart, config.breakEnd, 0)) {
            return;
        }
        candidates.add(start);
    }

    private static final class PlacementAttempt {
        final boolean success;
        final List<Room> rooms;
        final Map<Room, Invigilator> invigilators;
        final List<String> failureReasons;
        final List<String> notes;

        PlacementAttempt(boolean success, List<Room> rooms, Map<Room, Invigilator> invigilators,
                         List<String> failureReasons, List<String> notes) {
            this.success = success;
            this.rooms = rooms;
            this.invigilators = invigilators;
            this.failureReasons = failureReasons;
            this.notes = notes;
        }
    }

    private PlacementAttempt tryPlaceAt(Exam candidateExam, LocalDate date, LocalTime start, int bufferMinutes,
                                        List<ExamAssignment> activeBoard, List<Student> cohort,
                                        Map<String, Set<Integer>> rollSetsBySubject,
                                        List<Room> allRooms, List<Invigilator> allInvigilators,
                                        Map<Integer, Integer> invigilatorDutyCount,
                                        boolean allowIgnoreSelfId) {
        List<String> failures = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        if (date == null || start == null) {
            failures.add("Missing date or start time.");
            return new PlacementAttempt(false, Collections.emptyList(), Collections.emptyMap(), failures, notes);
        }
        LocalTime end;
        try {
            end = Exam.calculateEndTime(start, candidateExam.getDurationMinutes());
        } catch (RuntimeException ex) {
            failures.add(ex.getMessage());
            return new PlacementAttempt(false, Collections.emptyList(), Collections.emptyMap(), failures, notes);
        }

        Set<Integer> cohortRolls = rollSetsBySubject.getOrDefault(candidateExam.getSubjectCode(), Collections.emptySet());
        Set<Integer> busyRoomIds = new HashSet<>();
        Set<Integer> busyInvigIds = new HashSet<>();
        List<String> occupiedRoomSummaries = new ArrayList<>();

        for (ExamAssignment placed : activeBoard) {
            Exam p = placed.getExam();
            if (allowIgnoreSelfId && candidateExam.getExamId() > 0 && p.getExamId() == candidateExam.getExamId()) {
                continue;
            }
            if (!date.equals(p.getExamDate()) || !p.isScheduled()) continue;
            if (!Exam.intervalsOverlap(start, end, bufferMinutes, p.getStartTime(), p.getEndTime(), p.getBufferMinutes())) {
                continue;
            }

            // Student conflict check
            if (candidateExam.getSubjectCode().equalsIgnoreCase(p.getSubjectCode())) {
                failures.add("Overlaps another " + p.getSubjectCode() + " exam (" + p.getFormattedTimeRange() + ")");
            } else {
                Set<Integer> otherRolls = rollSetsBySubject.getOrDefault(p.getSubjectCode(), Collections.emptySet());
                int overlapCount = 0;
                for (Integer roll : cohortRolls) {
                    if (otherRolls.contains(roll)) overlapCount++;
                }
                if (overlapCount > 0) {
                    failures.add("Student conflict with " + p.getSubjectCode() + " (" + p.getFormattedTimeRange()
                        + ", " + overlapCount + " shared student(s))");
                }
            }

            for (Room r : placed.getRooms()) {
                busyRoomIds.add(r.getRoomId());
                occupiedRoomSummaries.add(r.getRoomName() + " [" + p.getSubjectCode() + " " + p.getFormattedTimeRange() + "]");
            }
            for (Invigilator inv : placed.getInvigilators().values()) {
                busyInvigIds.add(inv.getInvigilatorId());
            }
        }

        if (!failures.isEmpty()) {
            return new PlacementAttempt(false, Collections.emptyList(), Collections.emptyMap(), failures, notes);
        }

        List<Room> freeRooms = new ArrayList<>();
        int freeCapacity = 0;
        for (Room r : allRooms) {
            if (!busyRoomIds.contains(r.getRoomId())) {
                freeRooms.add(r);
                freeCapacity += r.capacity();
            }
        }

        if (freeRooms.isEmpty() || freeCapacity < cohort.size()) {
            String busyDetail = occupiedRoomSummaries.isEmpty() ? "" : "; busy: " + String.join(", ", occupiedRoomSummaries);
            failures.add("Insufficient free room capacity (need " + cohort.size() + " seats, "
                + freeCapacity + " free" + busyDetail + ")");
            return new PlacementAttempt(false, Collections.emptyList(), Collections.emptyMap(), failures, notes);
        }

        List<Room> chosenRooms = packRooms(freeRooms, cohort.size());

        List<Invigilator> freeInvigs = new ArrayList<>();
        for (Invigilator inv : allInvigilators) {
            if (!busyInvigIds.contains(inv.getInvigilatorId())) {
                freeInvigs.add(inv);
            }
        }

        if (freeInvigs.size() < chosenRooms.size()) {
            failures.add("Insufficient free invigilators (need " + chosenRooms.size()
                + ", only " + freeInvigs.size() + " free)");
            return new PlacementAttempt(false, Collections.emptyList(), Collections.emptyMap(), failures, notes);
        }

        Set<Integer> activeOnDateInvigIds = new HashSet<>();
        Map<Integer, Set<Integer>> roomsPreviouslyGuardedOnDate = new HashMap<>();
        for (ExamAssignment placed : activeBoard) {
            if (!date.equals(placed.getExam().getExamDate()) || !placed.getExam().isScheduled()) continue;
            for (Map.Entry<Room, Invigilator> e : placed.getInvigilators().entrySet()) {
                if (e.getValue() == null) continue;
                int invId = e.getValue().getInvigilatorId();
                activeOnDateInvigIds.add(invId);
                roomsPreviouslyGuardedOnDate
                    .computeIfAbsent(invId, k -> new HashSet<>())
                    .add(e.getKey().getRoomId());
            }
        }

        // Assign invigilators per room: preserve same-room / same-day continuity first so
        // untouched invigilators keep full contiguous availability for parallel exams,
        // then load-balance by fewest total duties across dates.
        Map<Room, Invigilator> assignedInvigs = new LinkedHashMap<>();
        List<Invigilator> remainingPool = new ArrayList<>(freeInvigs);
        for (Room room : chosenRooms) {
            remainingPool.sort((a, b) -> {
                boolean aSameRoom = roomsPreviouslyGuardedOnDate
                    .getOrDefault(a.getInvigilatorId(), Collections.emptySet())
                    .contains(room.getRoomId());
                boolean bSameRoom = roomsPreviouslyGuardedOnDate
                    .getOrDefault(b.getInvigilatorId(), Collections.emptySet())
                    .contains(room.getRoomId());
                if (aSameRoom != bSameRoom) return aSameRoom ? -1 : 1;

                boolean aActiveToday = activeOnDateInvigIds.contains(a.getInvigilatorId());
                boolean bActiveToday = activeOnDateInvigIds.contains(b.getInvigilatorId());
                if (aActiveToday != bActiveToday) return aActiveToday ? -1 : 1;

                int dutyCmp = Integer.compare(
                    invigilatorDutyCount.getOrDefault(a.getInvigilatorId(), 0),
                    invigilatorDutyCount.getOrDefault(b.getInvigilatorId(), 0)
                );
                if (dutyCmp != 0) return dutyCmp;
                return Integer.compare(a.getInvigilatorId(), b.getInvigilatorId());
            });
            assignedInvigs.put(room, remainingPool.remove(0));
        }

        if (cohort.isEmpty()) {
            notes.add("0 students enrolled yet; 1 room reserved.");
        }
        return new PlacementAttempt(true, chosenRooms, assignedInvigs, failures, notes);
    }

    /**
     * Selects minimal rooms covering studentCount:
     * 1. If a single free room fits all students, pick the smallest fitting room.
     * 2. Otherwise combine largest free rooms first to minimize room and invigilator usage.
     */
    public List<Room> packRooms(List<Room> freeRooms, int studentCount) {
        if (freeRooms.isEmpty()) return Collections.emptyList();
        if (studentCount <= 0) {
            Room smallest = Collections.min(freeRooms,
                Comparator.comparingInt(Room::capacity).thenComparingInt(Room::getRoomId));
            return Collections.singletonList(smallest);
        }

        Room bestSingle = null;
        for (Room r : freeRooms) {
            if (r.capacity() >= studentCount) {
                if (bestSingle == null || r.capacity() < bestSingle.capacity()
                    || (r.capacity() == bestSingle.capacity() && r.getRoomId() < bestSingle.getRoomId())) {
                    bestSingle = r;
                }
            }
        }
        if (bestSingle != null) {
            return Collections.singletonList(bestSingle);
        }

        List<Room> desc = new ArrayList<>(freeRooms);
        desc.sort(Comparator.comparingInt(Room::capacity).reversed().thenComparingInt(Room::getRoomId));
        List<Room> chosen = new ArrayList<>();
        int total = 0;
        for (Room r : desc) {
            chosen.add(r);
            total += r.capacity();
            if (total >= studentCount) break;
        }
        return chosen;
    }

    private List<Allocation> allocateSeatsForExam(Exam exam, List<Student> cohort, List<Room> rooms) {
        if (cohort.isEmpty()) return Collections.emptyList();
        List<Allocation> raw = seatingAlgorithm.allocate(exam.getExamDate(), exam.getSlot(), cohort, rooms);
        List<Allocation> tagged = new ArrayList<>(raw.size());
        for (Allocation a : raw) {
            tagged.add(new Allocation(
                exam.getExamId() > 0 ? exam.getExamId() : null,
                exam.getExamDate(),
                exam.getSlot(),
                a.getStudent(),
                a.getSeat()
            ));
        }
        return tagged;
    }

    private String buildPlacementNote(int studentCount, List<Room> rooms, int bufferMinutes) {
        StringBuilder sb = new StringBuilder();
        sb.append(studentCount).append(" student(s) in ").append(rooms.size()).append(" room(s)");
        if (bufferMinutes > 0) sb.append(", ").append(bufferMinutes).append("m buffer");
        return sb.toString();
    }
}
