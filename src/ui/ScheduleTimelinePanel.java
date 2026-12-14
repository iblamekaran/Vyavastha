package ui;

import model.Exam;
import model.ExamAssignment;
import model.ExamStatus;
import model.Invigilator;
import model.Room;
import model.Student;
import service.ConflictChecker;
import service.ExamService;
import service.RoomService;
import service.StudentService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Daily time-interval swimlane timeline visualizing concurrent and sequential
 * exams across rooms, durations, buffers, invigilators, and conflict status.
 */
public class ScheduleTimelinePanel extends JPanel {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final ExamService examService = new ExamService();
    private final RoomService roomService = new RoomService();
    private final StudentService studentService = new StudentService();
    private final ConflictChecker conflictChecker = new ConflictChecker();

    private final JComboBox<String> dateBox = UITheme.styleComboBox(new JComboBox<>());
    private final JLabel statusPill = UITheme.createPill(
        "Ready", UITheme.BG_SUBTLE, UITheme.INK_SECONDARY, UITheme.BORDER_STRONG
    );
    private final JLabel footerInfo = new JLabel(" ");
    private final TimelineCanvas canvas = new TimelineCanvas();

    public ScheduleTimelinePanel() {
        super(new BorderLayout(12, 12));
        setBackground(UITheme.BG_CANVAS);
        setBorder(BorderFactory.createEmptyBorder(12, 4, 4, 4));

        dateBox.setEditable(true);
        dateBox.setPreferredSize(new Dimension(140, 32));

        JButton loadBtn = UITheme.createPrimaryButton("Load Timeline");
        loadBtn.addActionListener(e -> refreshTimeline());

        JPanel controlsCard = UITheme.createCardPanel(10, 14);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        left.setOpaque(false);
        JLabel dLbl = new JLabel("Examination Date (yyyy-MM-dd):");
        dLbl.setFont(UITheme.font(Font.BOLD, 12));
        dLbl.setForeground(UITheme.INK_SECONDARY);
        left.add(dLbl);
        left.add(dateBox);
        left.add(loadBtn);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        right.setOpaque(false);
        right.add(statusPill);

        controlsCard.add(left, BorderLayout.WEST);
        controlsCard.add(right, BorderLayout.EAST);

        JPanel canvasCard = UITheme.createCardPanel(0, 0);
        JScrollPane scroll = UITheme.styleScrollPane(new JScrollPane(canvas));
        scroll.getViewport().setBackground(UITheme.BG_SURFACE);
        canvasCard.add(scroll, BorderLayout.CENTER);

        footerInfo.setFont(UITheme.font(Font.BOLD, 12));
        footerInfo.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));

        add(controlsCard, BorderLayout.NORTH);
        add(canvasCard, BorderLayout.CENTER);
        add(footerInfo, BorderLayout.SOUTH);

        refreshDatesAndTimeline();
    }

    public final void refreshDatesAndTimeline() {
        try {
            Object current = dateBox.getSelectedItem();
            Set<LocalDate> dates = new TreeSet<>();
            for (Exam e : examService.list()) {
                if (e.getExamDate() != null) dates.add(e.getExamDate());
            }
            dateBox.removeAllItems();
            for (LocalDate d : dates) dateBox.addItem(d.toString());
            if (current != null && !current.toString().isBlank()) {
                dateBox.setSelectedItem(current.toString());
            } else if (!dates.isEmpty()) {
                dateBox.setSelectedIndex(0);
            } else {
                dateBox.setSelectedItem("2026-12-10");
            }
            refreshTimeline();
        } catch (RuntimeException ex) {
            footerInfo.setText("Could not load dates: " + ex.getMessage());
            footerInfo.setForeground(UITheme.DANGER_HOVER);
        }
    }

    public void refreshTimeline() {
        try {
            Object raw = dateBox.getSelectedItem();
            LocalDate date = ExamService.parseDate(raw == null ? "2026-12-10" : raw.toString());
            List<ExamAssignment> allAssignments = examService.listAssignments();
            List<ExamAssignment> onDate = new ArrayList<>();
            for (ExamAssignment ea : allAssignments) {
                if (date.equals(ea.getExam().getExamDate()) && ea.getExam().isScheduled()) {
                    onDate.add(ea);
                }
            }
            onDate.sort(Comparator
                .comparing((ExamAssignment a) -> a.getExam().getStartTime())
                .thenComparing(a -> a.getExam().getSubjectCode()));

            List<Room> allRooms = roomService.list();
            List<Student> students = studentService.list();
            Map<String, Integer> subjectCounts = new LinkedHashMap<>();
            for (Student s : students) {
                for (String sub : s.getEnrolledSubjects()) {
                    subjectCounts.merge(sub, 1, Integer::sum);
                }
            }

            List<String> conflicts = conflictChecker.findScheduleErrors(onDate, students, Collections.emptyMap());
            canvas.setData(date, onDate, allRooms, subjectCounts);

            statusPill.setText(onDate.size() + " exam(s) on " + date);
            if (!conflicts.isEmpty()) {
                statusPill.setBackground(UITheme.DANGER_SOFT);
                statusPill.setForeground(UITheme.DANGER_HOVER);
                footerInfo.setText("Conflicts (" + conflicts.size() + "): " + String.join(" | ", conflicts));
                footerInfo.setForeground(UITheme.DANGER_HOVER);
            } else if (onDate.isEmpty()) {
                statusPill.setBackground(UITheme.BG_SUBTLE);
                statusPill.setForeground(UITheme.INK_SECONDARY);
                footerInfo.setText("No scheduled exams on " + date + ".");
                footerInfo.setForeground(UITheme.INK_MUTED);
            } else {
                statusPill.setBackground(UITheme.SUCCESS_SOFT);
                statusPill.setForeground(UITheme.SUCCESS_HOVER);
                footerInfo.setText("Verified: 0 overlapping student, room, or invigilator conflicts on " + date + ".");
                footerInfo.setForeground(UITheme.SUCCESS_HOVER);
            }
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private static final class TimelineCanvas extends JPanel {
        private static final int LEFT_LABEL_W = 148;
        private static final int TOP_AXIS_H = 44;
        private static final int ROW_H = 66;
        private static final int RIGHT_PAD = 28;
        private static final int PX_PER_HOUR = 96;

        private LocalDate date;
        private List<ExamAssignment> examsOnDate = Collections.emptyList();
        private List<Room> rooms = Collections.emptyList();
        private Map<String, Integer> subjectCounts = Collections.emptyMap();
        private List<ExamAssignment> unassignedRoomExams = Collections.emptyList();
        private int startHour = 8;
        private int endHour = 18;

        TimelineCanvas() {
            setBackground(UITheme.BG_SURFACE);
        }

        void setData(LocalDate date, List<ExamAssignment> examsOnDate,
                     List<Room> allRooms, Map<String, Integer> subjectCounts) {
            this.date = date;
            this.examsOnDate = examsOnDate;
            this.rooms = allRooms;
            this.subjectCounts = subjectCounts;

            List<ExamAssignment> unassigned = new ArrayList<>();
            int minH = 8;
            int maxH = 18;
            for (ExamAssignment ea : examsOnDate) {
                Exam ex = ea.getExam();
                if (ex.getStartTime() != null) {
                    minH = Math.min(minH, ex.getStartTime().getHour());
                }
                if (ex.getEffectiveEndTime() != null) {
                    int h = ex.getEffectiveEndTime().getHour() + (ex.getEffectiveEndTime().getMinute() > 0 ? 1 : 0);
                    maxH = Math.max(maxH, Math.min(24, h));
                }
                if (ea.getRooms().isEmpty()) {
                    unassigned.add(ea);
                }
            }
            this.startHour = Math.max(0, minH);
            this.endHour = Math.min(24, Math.max(startHour + 4, maxH));
            this.unassignedRoomExams = unassigned;

            int laneCount = allRooms.size() + (unassigned.isEmpty() ? 0 : 1);
            int width = LEFT_LABEL_W + (endHour - startHour) * PX_PER_HOUR + RIGHT_PAD;
            int height = TOP_AXIS_H + Math.max(1, laneCount) * ROW_H + 24;
            setPreferredSize(new Dimension(width, height));
            revalidate();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int totalWidth = Math.max(getWidth(), LEFT_LABEL_W + (endHour - startHour) * PX_PER_HOUR + RIGHT_PAD);
            int laneCount = rooms.size() + (unassignedRoomExams.isEmpty() ? 0 : 1);
            int gridHeight = Math.max(1, laneCount) * ROW_H;

            // Header bar
            g2.setColor(UITheme.BG_SUBTLE);
            g2.fillRect(0, 0, totalWidth, TOP_AXIS_H);
            g2.setColor(UITheme.BORDER_STRONG);
            g2.drawLine(0, TOP_AXIS_H, totalWidth, TOP_AXIS_H);

            g2.setFont(UITheme.font(Font.BOLD, 12));
            g2.setColor(UITheme.INK_SECONDARY);
            g2.drawString("Room / Lane", 16, 27);

            // Hour grid lines & labels
            for (int h = startHour; h <= endHour; h++) {
                int x = LEFT_LABEL_W + (h - startHour) * PX_PER_HOUR;
                g2.setColor(UITheme.BORDER);
                g2.drawLine(x, TOP_AXIS_H, x, TOP_AXIS_H + gridHeight);
                g2.setColor(UITheme.INK_MUTED);
                g2.setFont(UITheme.font(Font.BOLD, 11));
                g2.drawString(String.format("%02d:00", h), x - 14, 27);
            }

            if (rooms.isEmpty() && unassignedRoomExams.isEmpty()) {
                g2.setFont(UITheme.font(Font.PLAIN, 13));
                g2.setColor(UITheme.INK_MUTED);
                g2.drawString("Add rooms and schedule exams to view the daily timeline.", LEFT_LABEL_W + 20, TOP_AXIS_H + 38);
                g2.dispose();
                return;
            }

            int rowIdx = 0;
            for (Room room : rooms) {
                int y = TOP_AXIS_H + rowIdx * ROW_H;
                drawLaneRow(g2, y, totalWidth, room.getRoomName(), room.capacity() + " seats");
                for (ExamAssignment ea : examsOnDate) {
                    if (containsRoom(ea.getRooms(), room.getRoomId())) {
                        Invigilator inv = ea.getInvigilators().get(room);
                        drawExamBlock(g2, ea.getExam(), inv != null ? inv.getName() : "(No invigilator)", y);
                    }
                }
                rowIdx++;
            }

            if (!unassignedRoomExams.isEmpty()) {
                int y = TOP_AXIS_H + rowIdx * ROW_H;
                drawLaneRow(g2, y, totalWidth, "Unassigned Room", "Needs allocation");
                for (ExamAssignment ea : unassignedRoomExams) {
                    drawExamBlock(g2, ea.getExam(), "Run Allocation / Auto-Schedule", y);
                }
            }

            g2.dispose();
        }

        private void drawLaneRow(Graphics2D g2, int y, int totalWidth, String title, String subtitle) {
            g2.setColor(UITheme.BG_CANVAS);
            g2.fillRect(0, y, LEFT_LABEL_W, ROW_H);
            g2.setColor(UITheme.BORDER);
            g2.drawLine(0, y + ROW_H, totalWidth, y + ROW_H);
            g2.drawLine(LEFT_LABEL_W, y, LEFT_LABEL_W, y + ROW_H);

            g2.setFont(UITheme.font(Font.BOLD, 13));
            g2.setColor(UITheme.INK_PRIMARY);
            g2.drawString(title, 14, y + 28);
            g2.setFont(UITheme.font(Font.PLAIN, 11));
            g2.setColor(UITheme.INK_MUTED);
            g2.drawString(subtitle, 14, y + 46);
        }

        private void drawExamBlock(Graphics2D g2, Exam exam, String detailText, int rowY) {
            if (exam.getStartTime() == null || exam.getEndTime() == null) return;
            int x1 = timeToX(exam.getStartTime());
            int x2 = timeToX(exam.getEndTime());
            int w = Math.max(28, x2 - x1);
            int y = rowY + 8;
            int h = ROW_H - 16;

            SubjectColors.Palette palette = SubjectColors.forSubject(exam.getSubjectCode());

            // Buffer extension zone
            if (exam.getBufferMinutes() > 0) {
                int xBuf = timeToX(exam.getEffectiveEndTime());
                int bufW = Math.max(4, xBuf - x2);
                g2.setColor(new Color(226, 232, 240));
                g2.fillRoundRect(x2 - 4, y + 4, bufW + 4, h - 8, 6, 6);
                g2.setColor(UITheme.INK_MUTED);
                Stroke oldStroke = g2.getStroke();
                g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{4f, 3f}, 0));
                g2.drawRoundRect(x2 - 4, y + 4, bufW + 4, h - 8, 6, 6);
                g2.setStroke(oldStroke);
            }

            // Main block
            g2.setColor(palette.background);
            g2.fillRoundRect(x1, y, w, h, 8, 8);
            g2.setColor(palette.foreground);
            g2.fillRoundRect(x1, y, 5, h, 4, 4);

            Stroke oldStroke = g2.getStroke();
            if (exam.getStatus() != ExamStatus.APPROVED) {
                g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{5f, 3f}, 0));
            }
            g2.setColor(palette.foreground);
            g2.drawRoundRect(x1, y, w, h, 8, 8);
            g2.setStroke(oldStroke);

            Shape prevClip = g2.getClip();
            g2.clipRect(x1 + 8, y + 2, Math.max(1, w - 12), h - 4);

            int studCount = subjectCounts.getOrDefault(exam.getSubjectCode(), 0);
            String title = exam.getSubjectCode() + " (" + exam.getFormattedDuration() + ")";
            String subLine = exam.getStartTime().format(TIME_FMT) + "-" + exam.getEndTime().format(TIME_FMT)
                + " | " + studCount + " st | " + detailText;

            g2.setFont(UITheme.font(Font.BOLD, 12));
            g2.setColor(palette.foreground);
            g2.drawString(title, x1 + 10, y + 20);

            g2.setFont(UITheme.font(Font.PLAIN, 11));
            g2.setColor(UITheme.INK_SECONDARY);
            g2.drawString(subLine, x1 + 10, y + 37);

            g2.setClip(prevClip);
        }

        private int timeToX(LocalTime t) {
            double hoursFromStart = (t.toSecondOfDay() / 3600.0) - startHour;
            return LEFT_LABEL_W + (int) Math.round(hoursFromStart * PX_PER_HOUR);
        }

        private boolean containsRoom(List<Room> list, int roomId) {
            for (Room r : list) {
                if (r.getRoomId() == roomId) return true;
            }
            return false;
        }
    }
}
