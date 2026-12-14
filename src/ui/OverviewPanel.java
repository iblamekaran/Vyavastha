package ui;

import model.Exam;
import model.ExamStatus;
import model.SubjectConfig;
import service.ExamService;
import service.InvigilatorService;
import service.RoomService;
import service.StudentService;
import service.SubjectConfigService;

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
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Summary overview panel displaying live database metrics, room capacity
 * utilization, active exam subject counts, and quick tab shortcuts.
 */
public class OverviewPanel extends JPanel {
    private final StudentService studentService = new StudentService();
    private final RoomService roomService = new RoomService();
    private final ExamService examService = new ExamService();
    private final InvigilatorService invigilatorService = new InvigilatorService();
    private final SubjectConfigService subjectConfigService = new SubjectConfigService();

    private final JLabel studentsVal = createValueLabel(new Color(2, 132, 199));
    private final JLabel roomsVal = createValueLabel(UITheme.WARNING);
    private final JLabel capacityVal = createValueLabel(UITheme.SUCCESS);
    private final JLabel examsVal = createValueLabel(new Color(126, 34, 206));
    private final JLabel invigilatorsVal = createValueLabel(new Color(225, 29, 72));

    private final JProgressBar capacityBar = new JProgressBar(0, 100);
    private final JLabel capacityBadge = UITheme.createPill("0%", UITheme.BG_SUBTLE, UITheme.INK_SECONDARY, UITheme.BORDER_STRONG);
    private final JLabel capacityHint = new JLabel("Loading capacity...");
    private final JPanel subjectsWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
    private final JLabel statusLabel = new JLabel(" ");

    public OverviewPanel() {
        this(index -> {});
    }

    public OverviewPanel(IntConsumer tabNavigator) {
        super(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 14, 20));
        setBackground(UITheme.BG_CANVAS);

        JButton refreshBtn = UITheme.createSecondaryButton("Refresh Summary");
        refreshBtn.addActionListener(e -> refresh());
        JPanel header = UITheme.createSectionHeader(
            "Dashboard Overview",
            "Live examination readiness, room capacity utilization, and registered subjects",
            refreshBtn
        );

        JPanel metrics = new JPanel(new GridLayout(1, 5, 14, 14));
        metrics.setOpaque(false);
        metrics.add(buildKpiCard("Registered Students", studentsVal, new Color(2, 132, 199)));
        metrics.add(buildKpiCard("Exam Rooms", roomsVal, UITheme.WARNING));
        metrics.add(buildKpiCard("Seating Capacity", capacityVal, UITheme.SUCCESS));
        metrics.add(buildKpiCard("Scheduled Exams", examsVal, new Color(126, 34, 206)));
        metrics.add(buildKpiCard("Invigilators", invigilatorsVal, new Color(225, 29, 72)));

        JPanel capCard = buildCapacityCard();

        JPanel bottomGrid = new JPanel(new GridLayout(1, 2, 14, 14));
        bottomGrid.setOpaque(false);
        bottomGrid.add(buildSubjectsCard());
        bottomGrid.add(buildQuickActionsCard(tabNavigator));

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        metrics.setAlignmentX(LEFT_ALIGNMENT);
        capCard.setAlignmentX(LEFT_ALIGNMENT);
        bottomGrid.setAlignmentX(LEFT_ALIGNMENT);
        metrics.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));
        capCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 125));

        body.add(metrics);
        body.add(Box.createVerticalStrut(14));
        body.add(capCard);
        body.add(Box.createVerticalStrut(14));
        body.add(bottomGrid);

        JPanel bodyWrapper = new JPanel(new BorderLayout());
        bodyWrapper.setOpaque(false);
        bodyWrapper.add(body, BorderLayout.NORTH);

        statusLabel.setFont(UITheme.font(Font.BOLD, 12));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 2, 0, 2));

        add(header, BorderLayout.NORTH);
        add(bodyWrapper, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        refresh();
    }

    private JPanel buildCapacityCard() {
        JPanel capPanel = UITheme.createCardPanel(14, 18);
        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);

        JLabel capTitle = new JLabel("Room Capacity Utilization");
        capTitle.setFont(UITheme.font(Font.BOLD, 14));
        capTitle.setForeground(UITheme.INK_PRIMARY);
        topRow.add(capTitle, BorderLayout.WEST);
        topRow.add(capacityBadge, BorderLayout.EAST);

        capacityBar.setStringPainted(true);
        capacityBar.setFont(UITheme.font(Font.BOLD, 12));
        capacityBar.setPreferredSize(new Dimension(100, 26));
        capacityBar.setBackground(UITheme.BG_SUBTLE);
        capacityBar.setBorder(BorderFactory.createLineBorder(UITheme.BORDER, 1));

        capacityHint.setFont(UITheme.font(Font.PLAIN, 12));
        capacityHint.setForeground(UITheme.INK_MUTED);

        capPanel.add(topRow, BorderLayout.NORTH);
        capPanel.add(capacityBar, BorderLayout.CENTER);
        capPanel.add(capacityHint, BorderLayout.SOUTH);
        return capPanel;
    }

    private JPanel buildSubjectsCard() {
        JPanel subPanel = UITheme.createCardPanel(14, 18);
        JLabel subTitle = new JLabel("Registered Subjects Breakdown");
        subTitle.setFont(UITheme.font(Font.BOLD, 14));
        subTitle.setForeground(UITheme.INK_PRIMARY);
        subjectsWrap.setOpaque(false);
        subPanel.add(subTitle, BorderLayout.NORTH);
        subPanel.add(subjectsWrap, BorderLayout.CENTER);
        return subPanel;
    }

    private JPanel buildQuickActionsCard(IntConsumer tabNavigator) {
        JPanel card = UITheme.createCardPanel(14, 18);
        JLabel title = new JLabel("Quick Workflow Shortcuts");
        title.setFont(UITheme.font(Font.BOLD, 14));
        title.setForeground(UITheme.INK_PRIMARY);

        JPanel grid = new JPanel(new GridLayout(2, 2, 10, 10));
        grid.setOpaque(false);

        JButton studentsBtn = UITheme.createSecondaryButton("Manage Students");
        JButton roomsBtn = UITheme.createSecondaryButton("Configure Rooms");
        JButton allocateBtn = UITheme.createPrimaryButton("Run Seat Allocation");
        JButton reportsBtn = UITheme.createSuccessButton("Visual Seating Grid");

        studentsBtn.addActionListener(e -> tabNavigator.accept(1));
        roomsBtn.addActionListener(e -> tabNavigator.accept(2));
        allocateBtn.addActionListener(e -> tabNavigator.accept(5));
        reportsBtn.addActionListener(e -> tabNavigator.accept(6));

        grid.add(studentsBtn);
        grid.add(roomsBtn);
        grid.add(allocateBtn);
        grid.add(reportsBtn);

        JLabel tip = new JLabel("Step order: Students & Rooms -> Exams & Invigilators -> Allocation -> Reports");
        tip.setFont(UITheme.font(Font.PLAIN, 11));
        tip.setForeground(UITheme.INK_MUTED);

        card.add(title, BorderLayout.NORTH);
        card.add(grid, BorderLayout.CENTER);
        card.add(tip, BorderLayout.SOUTH);
        return card;
    }

    public final void refresh() {
        try {
            int studentCount = studentService.list().size();
            int roomCount = roomService.list().size();
            int totalCapacity = roomService.getTotalCapacity();
            List<Exam> exams = examService.list();
            int examCount = exams.size();
            long approvedCount = exams.stream().filter(e -> e.getStatus() == ExamStatus.APPROVED).count();
            int invCount = invigilatorService.list().size();

            studentsVal.setText(String.valueOf(studentCount));
            roomsVal.setText(String.valueOf(roomCount));
            capacityVal.setText(String.valueOf(totalCapacity));
            examsVal.setText(String.valueOf(examCount));
            invigilatorsVal.setText(String.valueOf(invCount));

            int pct = totalCapacity == 0 ? 0 : Math.min(100, (int) Math.round(studentCount * 100.0 / totalCapacity));
            capacityBar.setValue(pct);
            capacityBar.setString(studentCount + " / " + totalCapacity + " seats (" + pct + "%)");
            capacityBadge.setText(pct + "% Filled");

            if (studentCount > totalCapacity) {
                capacityBar.setForeground(UITheme.DANGER);
                capacityBadge.setBackground(UITheme.DANGER_SOFT);
                capacityBadge.setForeground(UITheme.DANGER_HOVER);
                capacityHint.setText("Warning: Insufficient seating capacity (" + (studentCount - totalCapacity) + " seats short).");
            } else {
                capacityBar.setForeground(UITheme.SUCCESS);
                capacityBadge.setBackground(UITheme.SUCCESS_SOFT);
                capacityBadge.setForeground(UITheme.SUCCESS_HOVER);
                capacityHint.setText("Capacity headroom: " + (totalCapacity - studentCount) + " vacant seats available.");
            }

            subjectsWrap.removeAll();
            List<String> subjects = studentService.getAllSubjectCodes();
            if (subjects.isEmpty()) {
                JLabel empty = new JLabel("No students registered yet.");
                empty.setForeground(UITheme.INK_MUTED);
                subjectsWrap.add(empty);
            } else {
                for (String code : subjects) {
                    int count = studentService.filterBySubject(code).size();
                    int durMin = subjectConfigService.getDurationMinutes(code);
                    SubjectColors.Palette palette = SubjectColors.forSubject(code);
                    JLabel pill = UITheme.createPill(
                        code + " (" + SubjectConfig.formatDuration(durMin) + ") : " + count + " students",
                        palette.background,
                        palette.foreground,
                        palette.border
                    );
                    pill.setFont(UITheme.font(Font.BOLD, 12));
                    subjectsWrap.add(pill);
                }
            }
            subjectsWrap.revalidate();
            subjectsWrap.repaint();

            statusLabel.setText("Connected to MySQL database — " + approvedCount + "/" + examCount
                + " exam(s) approved and ready for allocation.");
            statusLabel.setForeground(UITheme.SUCCESS_HOVER);
        } catch (RuntimeException ex) {
            statusLabel.setText("Database unavailable: " + ex.getMessage());
            statusLabel.setForeground(UITheme.DANGER_HOVER);
        }
    }

    private static JLabel createValueLabel(Color color) {
        JLabel label = new JLabel("0", SwingConstants.LEFT);
        label.setFont(UITheme.font(Font.BOLD, 28));
        label.setForeground(color);
        return label;
    }

    private static JPanel buildKpiCard(String caption, JLabel valueLabel, Color accent) {
        JPanel card = UITheme.createAccentCard(accent, 14, 16);
        JLabel label = new JLabel(caption);
        label.setFont(UITheme.font(Font.BOLD, 12));
        label.setForeground(UITheme.INK_MUTED);
        card.add(valueLabel, BorderLayout.CENTER);
        card.add(label, BorderLayout.SOUTH);
        return card;
    }
}
