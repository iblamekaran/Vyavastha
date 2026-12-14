package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Snapshot pairing a scheduled Exam with its allocated rooms and invigilators.
 */
public class ExamAssignment {
    private final Exam exam;
    private final List<Room> rooms;
    private final Map<Room, Invigilator> invigilators;

    public ExamAssignment(Exam exam, List<Room> rooms, Map<Room, Invigilator> invigilators) {
        this.exam = exam;
        this.rooms = Collections.unmodifiableList(new ArrayList<>(rooms));
        this.invigilators = Collections.unmodifiableMap(new LinkedHashMap<>(invigilators));
    }

    public Exam getExam() { return exam; }
    public List<Room> getRooms() { return rooms; }
    public Map<Room, Invigilator> getInvigilators() { return invigilators; }

    public int totalAssignedCapacity() {
        int sum = 0;
        for (Room r : rooms) sum += r.capacity();
        return sum;
    }
}
