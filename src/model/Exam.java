package model;

import exception.ValidationException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Examination schedule entry supporting variable durations, time intervals,
 * configurable post-exam buffers, approval status, and diagnostic notes.
 */
public class Exam {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final int examId;
    private final String subjectCode;
    private final LocalDate examDate;
    private final String slot;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final int durationMinutes;
    private final int bufferMinutes;
    private final ExamStatus status;
    private final String scheduleNotes;

    public Exam(int examId, String subjectCode, LocalDate examDate, String slot) {
        this(
            examId,
            subjectCode,
            examDate,
            slot,
            inferDefaultStartTime(slot),
            inferDefaultStartTime(slot) != null ? inferDefaultStartTime(slot).plusMinutes(180) : null,
            180,
            0,
            ExamStatus.DRAFT,
            ""
        );
    }

    public Exam(int examId, String subjectCode, LocalDate examDate, LocalTime startTime,
                int durationMinutes, int bufferMinutes, ExamStatus status, String scheduleNotes) {
        this(
            examId,
            subjectCode,
            examDate,
            formatSlotLabel(startTime, startTime != null ? calculateEndTime(startTime, durationMinutes) : null),
            startTime,
            startTime != null ? calculateEndTime(startTime, durationMinutes) : null,
            durationMinutes,
            bufferMinutes,
            status,
            scheduleNotes
        );
    }

    public Exam(int examId, String subjectCode, LocalDate examDate, String slot,
                LocalTime startTime, LocalTime endTime, int durationMinutes,
                int bufferMinutes, ExamStatus status, String scheduleNotes) {
        this.examId = examId;
        this.subjectCode = subjectCode == null ? "" : subjectCode.trim().toUpperCase();
        this.examDate = examDate;
        this.startTime = startTime;
        this.durationMinutes = durationMinutes;
        this.bufferMinutes = Math.max(0, bufferMinutes);
        this.endTime = (endTime != null) ? endTime : (startTime != null ? calculateEndTime(startTime, durationMinutes) : null);
        this.slot = (slot == null || slot.isBlank()) ? formatSlotLabel(this.startTime, this.endTime) : slot.trim();
        this.status = status == null ? ExamStatus.DRAFT : status;
        this.scheduleNotes = scheduleNotes == null ? "" : scheduleNotes;
    }

    public static LocalTime calculateEndTime(LocalTime startTime, int durationMinutes) {
        if (startTime == null) {
            throw new ValidationException("Start time cannot be empty when calculating end time");
        }
        if (durationMinutes < 15 || durationMinutes > 720) {
            throw new ValidationException("Exam duration must be between 15 minutes and 12 hours (720 minutes)");
        }
        long totalSeconds = startTime.toSecondOfDay() + durationMinutes * 60L;
        if (totalSeconds > 23 * 3600L + 59 * 60L) {
            throw new ValidationException("Exam ending time (" + startTime + " + "
                + SubjectConfig.formatDuration(durationMinutes) + ") exceeds 23:59 on the same day");
        }
        return startTime.plusMinutes(durationMinutes);
    }

    public static String formatSlotLabel(LocalTime start, LocalTime end) {
        if (start == null || end == null) return "UNSCHEDULED";
        return start.format(TIME_FMT) + "-" + end.format(TIME_FMT);
    }

    public static LocalTime inferDefaultStartTime(String slot) {
        if (slot == null) return null;
        switch (slot.trim().toUpperCase()) {
            case "MORNING": return LocalTime.of(9, 0);
            case "AFTERNOON": return LocalTime.of(13, 30);
            case "EVENING": return LocalTime.of(17, 30);
            default: return null;
        }
    }

    public int getExamId() { return examId; }
    public String getSubjectCode() { return subjectCode; }
    public LocalDate getExamDate() { return examDate; }
    public String getSlot() { return slot; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public int getDurationMinutes() { return durationMinutes; }
    public int getBufferMinutes() { return bufferMinutes; }
    public ExamStatus getStatus() { return status; }
    public String getScheduleNotes() { return scheduleNotes; }

    public boolean isScheduled() {
        return examDate != null && startTime != null && endTime != null && status != ExamStatus.UNSCHEDULED;
    }

    public LocalTime getEffectiveEndTime() {
        if (endTime == null) return null;
        long sec = Math.min(23 * 3600L + 59 * 60L + 59L, endTime.toSecondOfDay() + bufferMinutes * 60L);
        return LocalTime.ofSecondOfDay(sec);
    }

    public String getFormattedTimeRange() {
        if (startTime == null || endTime == null) return "Unscheduled";
        return startTime.format(TIME_FMT) + " - " + endTime.format(TIME_FMT);
    }

    public String getFormattedDuration() {
        return SubjectConfig.formatDuration(durationMinutes);
    }

    public boolean overlapsWith(Exam other) {
        if (other == null || !this.isScheduled() || !other.isScheduled()) return false;
        if (!Objects.equals(this.examDate, other.examDate)) return false;
        return intervalsOverlap(
            this.startTime, this.endTime, this.bufferMinutes,
            other.startTime, other.endTime, other.bufferMinutes
        );
    }

    /**
     * Two intervals [startA, endA + bufA) and [startB, endB + bufB) overlap iff
     * startA < endB + bufB and startB < endA + bufA.
     */
    public static boolean intervalsOverlap(LocalTime startA, LocalTime endA, int bufA,
                                           LocalTime startB, LocalTime endB, int bufB) {
        if (startA == null || endA == null || startB == null || endB == null) return false;
        long sA = startA.toSecondOfDay();
        long eA = endA.toSecondOfDay() + Math.max(0, bufA) * 60L;
        long sB = startB.toSecondOfDay();
        long eB = endB.toSecondOfDay() + Math.max(0, bufB) * 60L;
        return sA < eB && sB < eA;
    }

    public Exam withScheduling(LocalDate newDate, LocalTime newStart, int newDurationMinutes,
                               int newBufferMinutes, ExamStatus newStatus, String newNotes) {
        LocalTime newEnd = (newStart != null) ? calculateEndTime(newStart, newDurationMinutes) : null;
        String newSlot = formatSlotLabel(newStart, newEnd);
        return new Exam(examId, subjectCode, newDate, newSlot, newStart, newEnd,
            newDurationMinutes, newBufferMinutes, newStatus, newNotes);
    }

    public Exam withStatus(ExamStatus newStatus, String newNotes) {
        return new Exam(examId, subjectCode, examDate, slot, startTime, endTime,
            durationMinutes, bufferMinutes, newStatus, newNotes);
    }

    @Override
    public String toString() {
        String datePart = examDate == null ? "No Date" : examDate.toString();
        return "#" + examId + " " + subjectCode + " | " + datePart + " | "
            + getFormattedTimeRange() + " (" + getFormattedDuration() + ")";
    }
}
