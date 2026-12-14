package model;

import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

public class Student {
    private final int rollNo;
    private String name;
    private String subjectCode;
    private final Set<String> enrolledSubjects = new TreeSet<>();

    public Student(int rollNo, String name, String subjectCode) {
        this(rollNo, name, subjectCode, Collections.emptyList());
    }

    public Student(int rollNo, String name, String subjectCode, Collection<String> enrollments) {
        this.rollNo = rollNo;
        this.name = name;
        this.subjectCode = normalize(subjectCode);
        if (!this.subjectCode.isEmpty()) {
            this.enrolledSubjects.add(this.subjectCode);
        }
        if (enrollments != null) {
            for (String code : enrollments) {
                String norm = normalize(code);
                if (!norm.isEmpty()) {
                    this.enrolledSubjects.add(norm);
                }
            }
        }
        if (this.subjectCode.isEmpty() && !this.enrolledSubjects.isEmpty()) {
            this.subjectCode = this.enrolledSubjects.iterator().next();
        }
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toUpperCase();
    }

    public int getRollNo() { return rollNo; }
    public String getName() { return name; }
    public String getSubjectCode() { return subjectCode; }
    public void setName(String name) { this.name = name; }

    public void setSubjectCode(String subjectCode) {
        this.subjectCode = normalize(subjectCode);
        if (!this.subjectCode.isEmpty()) {
            this.enrolledSubjects.add(this.subjectCode);
        }
    }

    public Set<String> getEnrolledSubjects() {
        return Collections.unmodifiableSet(enrolledSubjects);
    }

    public void setEnrolledSubjects(Collection<String> subjects) {
        enrolledSubjects.clear();
        if (subjects != null) {
            for (String s : subjects) {
                String norm = normalize(s);
                if (!norm.isEmpty()) enrolledSubjects.add(norm);
            }
        }
        if (!enrolledSubjects.isEmpty() && (subjectCode.isEmpty() || !enrolledSubjects.contains(subjectCode))) {
            subjectCode = enrolledSubjects.iterator().next();
        }
    }

    public boolean hasSubject(String code) {
        String norm = normalize(code);
        return !norm.isEmpty() && (enrolledSubjects.contains(norm) || subjectCode.equals(norm));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Student)) return false;
        return rollNo == ((Student) o).rollNo;
    }

    @Override
    public int hashCode() { return Objects.hash(rollNo); }

    @Override
    public String toString() { return rollNo + " - " + name + " (" + subjectCode + ")"; }
}
