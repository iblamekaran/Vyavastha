package model;

/**
 * Lifecycle status of an examination entry in the scheduling workflow.
 */
public enum ExamStatus {
    DRAFT,
    PROPOSED,
    APPROVED,
    UNSCHEDULED;

    public static ExamStatus fromString(String value) {
        if (value == null || value.isBlank()) return DRAFT;
        try {
            return ExamStatus.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return DRAFT;
        }
    }
}
