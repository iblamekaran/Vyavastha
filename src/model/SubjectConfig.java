package model;

import java.util.Objects;

/**
 * Subject-level examination metadata and configurable default duration.
 */
public class SubjectConfig {
    private final String subjectCode;
    private String subjectName;
    private int durationMinutes;

    public SubjectConfig(String subjectCode, String subjectName, int durationMinutes) {
        this.subjectCode = subjectCode == null ? "" : subjectCode.trim().toUpperCase();
        this.subjectName = subjectName == null ? "" : subjectName.trim();
        this.durationMinutes = durationMinutes;
    }

    public String getSubjectCode() { return subjectCode; }
    public String getSubjectName() { return subjectName; }
    public int getDurationMinutes() { return durationMinutes; }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName == null ? "" : subjectName.trim();
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public int getHoursPart() { return durationMinutes / 60; }
    public int getMinutesPart() { return durationMinutes % 60; }

    public static String formatDuration(int totalMinutes) {
        int hrs = totalMinutes / 60;
        int mins = totalMinutes % 60;
        if (hrs > 0 && mins > 0) return hrs + "h " + String.format("%02dm", mins);
        if (hrs > 0) return hrs + "h 00m";
        return mins + "m";
    }

    public String formattedDuration() {
        return formatDuration(durationMinutes);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SubjectConfig)) return false;
        return subjectCode.equals(((SubjectConfig) o).subjectCode);
    }

    @Override
    public int hashCode() { return Objects.hash(subjectCode); }

    @Override
    public String toString() {
        String label = subjectName.isEmpty() ? subjectCode : subjectCode + " (" + subjectName + ")";
        return label + " - " + formattedDuration();
    }
}
