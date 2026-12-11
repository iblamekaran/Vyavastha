package ui;

import service.ExamService;
import service.InvigilatorService;
import service.RoomService;
import service.StudentService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;

/**
 * Summary overview panel displaying live database metrics, room capacity
 * utilization, and active exam subject counts in pure Java Swing.
 */
public class OverviewPanel extends JPanel {
    private final StudentService studentService = new StudentService();
    private final RoomService roomService = new RoomService();
    private final ExamService examService = new ExamService();
    private final InvigilatorService invigilatorService = new InvigilatorService();

    private final JLabel studentsVal = createValueLabel(new Color(2, 132, 199));
    private final JLabel roomsVal = createValueLabel(new Color(217, 119, 6));
    private final JLabel capacityVal = createValueLabel(new Color(5, 150, 105));
    private final JLabel examsVal = createValueLabel(new Color(147, 51, 234));
    private final JLabel invigilatorsVal = createValueLabel(new Color(225, 29, 72));

    private final JProgressBar capacityBar = new JProgressBar(0, 100);
    private final JLabel capacityHint = new JLabel("Loading capacity...");
    private final JPanel subjectsWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
    private final JLabel statusLabel = new JLabel(" ");

    public OverviewPanel() {
        super(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        setBackground(new Color(248, 250, 252));

        // Header banner
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(49, 46, 129));
        header.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("VYAVASTHA - Exam Seating & Invigilation System");
        title.setForeground(Color.WHITE);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        JLabel subtitle = new JLabel("Pure Java Swing Desktop Dashboard backed by JDBC & MySQL");
        subtitle.setForeground(new Color(224, 231, 255));
        subtitle.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        titleBox.add(title);
        titleBox.add(Box.createVerticalStrut(4));
        titleBox.add(subtitle);

        JButton refreshBtn = new JButton("Refresh Summary");
        refreshBtn.addActionListener(e -> refresh());
        JPanel btnWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 6));
        btnWrap.setOpaque(false);
        btnWrap.add(refreshBtn);

        header.add(titleBox, BorderLayout.CENTER);
        header.add(btnWrap, BorderLayout.EAST);

        // Metrics row
        JPanel metrics = new JPanel(new GridLayout(1, 5, 12, 12));
        metrics.setOpaque(false);
        metrics.add(buildCard("Registered Students", studentsVal));
        metrics.add(buildCard("Exam Rooms", roomsVal));
        metrics.add(buildCard("Seating Capacity", capacityVal));
        metrics.add(buildCard("Scheduled Exams", examsVal));
        metrics.add(buildCard("Invigilators", invigilatorsVal));

        // Capacity utilization card
        JPanel capPanel = new JPanel(new BorderLayout(8, 8));
        capPanel.setBackground(Color.WHITE);
        capPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(226, 232, 240)),
            BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));
        JLabel capTitle = new JLabel("Room Capacity Utilization");
        capTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        capacityBar.setStringPainted(true);
        capacityBar.setPreferredSize(new java.awt.Dimension(100, 22));
        capacityHint.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        capacityHint.setForeground(new Color(100, 116, 139));
        capPanel.add(capTitle, BorderLayout.NORTH);
        capPanel.add(capacityBar, BorderLayout.CENTER);
        capPanel.add(capacityHint, BorderLayout.SOUTH);

        // Subjects breakdown card
        JPanel subPanel = new JPanel(new BorderLayout(8, 8));
        subPanel.setBackground(Color.WHITE);
        subPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(226, 232, 240)),
            BorderFactory.createEmptyBorder(14, 16, 14, 16)
        ));
        JLabel subTitle = new JLabel("Registered Subjects Breakdown");
        subTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        subjectsWrap.setOpaque(false);
        subPanel.add(subTitle, BorderLayout.NORTH);
        subPanel.add(subjectsWrap, BorderLayout.CENTER);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        metrics.setAlignmentX(LEFT_ALIGNMENT);
        capPanel.setAlignmentX(LEFT_ALIGNMENT);
        subPanel.setAlignmentX(LEFT_ALIGNMENT);
        metrics.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 100));
        capPanel.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 110));
        body.add(metrics);
        body.add(Box.createVerticalStrut(12));
        body.add(capPanel);
        body.add(Box.createVerticalStrut(12));
        body.add(subPanel);

        JPanel bodyWrapper = new JPanel(new BorderLayout());
        bodyWrapper.setOpaque(false);
        bodyWrapper.add(body, BorderLayout.NORTH);

        statusLabel.setForeground(new Color(185, 28, 28));
        statusLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));

        add(header, BorderLayout.NORTH);
        add(bodyWrapper, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        refresh();
    }

    public final void refresh() {
        try {
            int studentCount = studentService.list().size();
            int roomCount = roomService.list().size();
            int totalCapacity = roomService.getTotalCapacity();
            int examCount = examService.list().size();
            int invCount = invigilatorService.list().size();

            studentsVal.setText(String.valueOf(studentCount));
            roomsVal.setText(String.valueOf(roomCount));
            capacityVal.setText(String.valueOf(totalCapacity));
            examsVal.setText(String.valueOf(examCount));
            invigilatorsVal.setText(String.valueOf(invCount));

            int pct = totalCapacity == 0 ? 0 : Math.min(100, (int) Math.round(studentCount * 100.0 / totalCapacity));
            capacityBar.setValue(pct);
            capacityBar.setString(studentCount + " / " + totalCapacity + " seats (" + pct + "%)");
            if (studentCount > totalCapacity) {
                capacityBar.setForeground(new Color(220, 38, 38));
                capacityHint.setText("Warning: Insufficient seating capacity (" + (studentCount - totalCapacity) + " seats short).");
            } else {
                capacityBar.setForeground(new Color(16, 185, 129));
                capacityHint.setText("Capacity headroom: " + (totalCapacity - studentCount) + " vacant seats available.");
            }

            subjectsWrap.removeAll();
            List<String> subjects = studentService.getAllSubjectCodes();
            if (subjects.isEmpty()) {
                subjectsWrap.add(new JLabel("No students registered yet."));
            } else {
                for (String code : subjects) {
                    int count = studentService.filterBySubject(code).size();
                    SubjectColors.Palette palette = SubjectColors.forSubject(code);
                    JLabel pill = new JLabel(" " + code + " : " + count + " students ");
                    pill.setOpaque(true);
                    pill.setBackground(palette.background);
                    pill.setForeground(palette.foreground);
                    pill.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                    pill.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(palette.border),
                        BorderFactory.createEmptyBorder(5, 8, 5, 8)
                    ));
                    subjectsWrap.add(pill);
                }
            }
            subjectsWrap.revalidate();
            subjectsWrap.repaint();
            statusLabel.setText("Connected to MySQL database. Switch tabs above to manage data or run allocations.");
            statusLabel.setForeground(new Color(4, 120, 87));
        } catch (RuntimeException ex) {
            statusLabel.setText("Database unavailable: " + ex.getMessage());
            statusLabel.setForeground(new Color(185, 28, 28));
        }
    }

    private static JLabel createValueLabel(Color color) {
        JLabel label = new JLabel("0", SwingConstants.LEFT);
        label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        label.setForeground(color);
        return label;
    }

    private static JPanel buildCard(String caption, JLabel valueLabel) {
        JPanel card = new JPanel(new BorderLayout(4, 6));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(226, 232, 240)),
            BorderFactory.createEmptyBorder(12, 14, 12, 14)
        ));
        JLabel label = new JLabel(caption);
        label.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        label.setForeground(new Color(100, 116, 139));
        card.add(valueLabel, BorderLayout.CENTER);
        card.add(label, BorderLayout.SOUTH);
        return card;
    }
}
