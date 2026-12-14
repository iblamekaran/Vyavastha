package ui;

import model.Exam;
import model.Invigilator;
import model.Room;
import service.AllocationService;
import service.ExamService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AllocationPanel extends JPanel {
    private final AllocationService service = new AllocationService();
    private final ExamService examService = new ExamService();

    // Interval Exam Mode controls
    private final JComboBox<Exam> examSelector = UITheme.styleComboBox(new JComboBox<>());
    private final JLabel availabilityLabel = new JLabel("Select a scheduled exam to inspect free rooms and invigilators.");
    private final JCheckBox autoPickRoomsCheck = UITheme.styleCheckBox(
        new JCheckBox("Auto-select optimal free rooms & invigilators", true)
    );
    private final JPanel manualRoomPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
    private final Map<Room, JCheckBox> manualRoomChecks = new LinkedHashMap<>();

    // Legacy Session Mode controls
    private final JTextField dateField = UITheme.styleField(new JTextField("2026-12-10", 10));
    private final JComboBox<String> slotBox = UITheme.styleComboBox(
        new JComboBox<>(ExamService.SLOTS.toArray(new String[0]))
    );

    private final JLabel statusBadge = UITheme.createPill(
        "Ready", UITheme.BG_SUBTLE, UITheme.INK_SECONDARY, UITheme.BORDER_STRONG
    );
    private final JLabel seatedVal = createMetricLabel(UITheme.BRAND);
    private final JLabel roomsVal = createMetricLabel(UITheme.SUCCESS);
    private final JLabel warningsVal = createMetricLabel(UITheme.WARNING);
    private final JTextArea output = new JTextArea();

    public AllocationPanel() {
        super(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        setBackground(UITheme.BG_CANVAS);

        JPanel header = UITheme.createSectionHeader(
            "Seat & Invigilator Allocation",
            "Allocate seats and invigilators per scheduled exam time interval or legacy fixed session",
            statusBadge
        );

        JTabbedPane modeTabs = new JTabbedPane();
        UITheme.styleTabbedPane(modeTabs);
        modeTabs.addTab("By Scheduled Exam (Time Interval)", buildIntervalControls());
        modeTabs.addTab("By Fixed Session (Legacy Slot)", buildLegacyControls());

        JPanel statsStrip = new JPanel(new GridLayout(1, 3, 12, 12));
        statsStrip.setOpaque(false);
        statsStrip.add(buildStatCard("Students Seated", seatedVal, UITheme.BRAND));
        statsStrip.add(buildStatCard("Rooms Used", roomsVal, UITheme.SUCCESS));
        statsStrip.add(buildStatCard("Adjacency Warnings", warningsVal, UITheme.WARNING));
        statsStrip.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));

        JPanel northStack = new JPanel();
        northStack.setOpaque(false);
        northStack.setLayout(new BoxLayout(northStack, BoxLayout.Y_AXIS));
        header.setAlignmentX(LEFT_ALIGNMENT);
        modeTabs.setAlignmentX(LEFT_ALIGNMENT);
        statsStrip.setAlignmentX(LEFT_ALIGNMENT);
        northStack.add(header);
        northStack.add(Box.createVerticalStrut(12));
        northStack.add(modeTabs);
        northStack.add(Box.createVerticalStrut(12));
        northStack.add(statsStrip);

        JPanel logCard = UITheme.createCardPanel(14, 16);
        JLabel logTitle = new JLabel("Allocation Result & Invigilator Assignments");
        logTitle.setFont(UITheme.font(Font.BOLD, 14));
        logTitle.setForeground(UITheme.INK_PRIMARY);

        output.setEditable(false);
        output.setFont(UITheme.mono(Font.PLAIN, 13));
        output.setForeground(UITheme.INK_PRIMARY);
        output.setBackground(UITheme.BG_CANVAS);
        output.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        output.setText("Select a scheduled exam (or legacy session), then run allocation.\n"
            + "Overlapping exams cannot share students, rooms, or invigilators.");

        logCard.add(logTitle, BorderLayout.NORTH);
        logCard.add(UITheme.styleScrollPane(new JScrollPane(output)), BorderLayout.CENTER);

        add(northStack, BorderLayout.NORTH);
        add(logCard, BorderLayout.CENTER);

        refreshExams();
    }

    private JPanel buildIntervalControls() {
        JPanel card = UITheme.createCardPanel(12, 14);
        examSelector.setPreferredSize(new Dimension(420, 32));
        examSelector.addActionListener(e -> updateAvailabilityDisplay());

        JButton refreshBtn = UITheme.createSecondaryButton("Refresh");
        JButton allocateBtn = UITheme.createPrimaryButton("Allocate Selected Exam");
        JButton allocateDateBtn = UITheme.createSuccessButton("Allocate All on Date");
        JButton clearBtn = UITheme.createDangerButton("Clear Exam");

        refreshBtn.addActionListener(e -> refreshExams());
        allocateBtn.addActionListener(e -> runExamAllocation());
        allocateDateBtn.addActionListener(e -> runDateAllocation());
        clearBtn.addActionListener(e -> clearExamAllocation());

        JPanel topRow = new JPanel(new BorderLayout(8, 4));
        topRow.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        left.setOpaque(false);
        JLabel exLbl = new JLabel("Exam:");
        exLbl.setFont(UITheme.font(Font.BOLD, 12));
        exLbl.setForeground(UITheme.INK_SECONDARY);
        left.add(exLbl);
        left.add(examSelector);
        left.add(refreshBtn);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        right.setOpaque(false);
        right.add(allocateBtn);
        right.add(allocateDateBtn);
        right.add(clearBtn);

        topRow.add(left, BorderLayout.WEST);
        topRow.add(right, BorderLayout.EAST);

        availabilityLabel.setFont(UITheme.font(Font.PLAIN, 12));
        availabilityLabel.setForeground(UITheme.INK_SECONDARY);

        manualRoomPanel.setOpaque(false);
        manualRoomPanel.setVisible(false);
        autoPickRoomsCheck.addActionListener(e -> {
            manualRoomPanel.setVisible(!autoPickRoomsCheck.isSelected());
            revalidate();
            repaint();
        });

        JPanel midWrap = new JPanel();
        midWrap.setOpaque(false);
        midWrap.setLayout(new BoxLayout(midWrap, BoxLayout.Y_AXIS));
        availabilityLabel.setAlignmentX(LEFT_ALIGNMENT);
        autoPickRoomsCheck.setAlignmentX(LEFT_ALIGNMENT);
        manualRoomPanel.setAlignmentX(LEFT_ALIGNMENT);
        midWrap.add(availabilityLabel);
        midWrap.add(Box.createVerticalStrut(4));
        midWrap.add(autoPickRoomsCheck);
        midWrap.add(manualRoomPanel);

        card.add(topRow, BorderLayout.NORTH);
        card.add(midWrap, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildLegacyControls() {
        JPanel controlsCard = UITheme.createCardPanel(12, 16);
        JButton runButton = UITheme.createPrimaryButton("Run Session Allocation");
        JButton clearButton = UITheme.createDangerButton("Clear Session");

        JPanel formLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        formLeft.setOpaque(false);
        JLabel dateLbl = new JLabel("Date (yyyy-MM-dd):");
        dateLbl.setFont(UITheme.font(Font.BOLD, 12));
        dateLbl.setForeground(UITheme.INK_SECONDARY);
        JLabel slotLbl = new JLabel("Slot:");
        slotLbl.setFont(UITheme.font(Font.BOLD, 12));
        slotLbl.setForeground(UITheme.INK_SECONDARY);
        formLeft.add(dateLbl);
        formLeft.add(dateField);
        formLeft.add(slotLbl);
        formLeft.add(slotBox);

        JPanel btnRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        btnRight.setOpaque(false);
        btnRight.add(runButton);
        btnRight.add(clearButton);

        controlsCard.add(formLeft, BorderLayout.CENTER);
        controlsCard.add(btnRight, BorderLayout.EAST);

        runButton.addActionListener(e -> runAllocation());
        clearButton.addActionListener(e -> clearSession());
        return controlsCard;
    }

    public final void refreshExams() {
        try {
            Exam prev = (Exam) examSelector.getSelectedItem();
            int prevId = prev == null ? -1 : prev.getExamId();
            examSelector.removeAllItems();
            for (Exam e : examService.list()) {
                if (e.isScheduled()) examSelector.addItem(e);
            }
            if (prevId > 0) {
                for (int i = 0; i < examSelector.getItemCount(); i++) {
                    if (examSelector.getItemAt(i).getExamId() == prevId) {
                        examSelector.setSelectedIndex(i);
                        break;
                    }
                }
            }
            updateAvailabilityDisplay();
        } catch (RuntimeException ex) {
            availabilityLabel.setText("Database unavailable: " + ex.getMessage());
            availabilityLabel.setForeground(UITheme.DANGER_HOVER);
        }
    }

    private void updateAvailabilityDisplay() {
        manualRoomPanel.removeAll();
        manualRoomChecks.clear();
        Exam selected = (Exam) examSelector.getSelectedItem();
        if (selected == null) {
            availabilityLabel.setText("No scheduled exams found. Schedule exams in the Exams tab first.");
            availabilityLabel.setForeground(UITheme.INK_MUTED);
            return;
        }
        try {
            AllocationService.AvailabilitySnapshot snap = service.getAvailabilityForExam(selected);
            int freeSeats = 0;
            for (Room r : snap.freeRooms) freeSeats += r.capacity();
            availabilityLabel.setText(String.format(
                "Interval %s (%s)  |  Enrolled: %d  |  Free Rooms: %d (%d seats)  |  Busy Rooms: %d  |  Free Invigilators: %d",
                selected.getFormattedTimeRange(), selected.getFormattedDuration(),
                snap.enrolledStudentCount, snap.freeRooms.size(), freeSeats,
                snap.busyRooms.size(), snap.freeInvigilators.size()
            ));
            availabilityLabel.setForeground(freeSeats >= snap.enrolledStudentCount
                ? UITheme.INK_SECONDARY : UITheme.DANGER_HOVER);

            for (Room r : snap.freeRooms) {
                JCheckBox cb = UITheme.styleCheckBox(new JCheckBox(r.getRoomName() + " (" + r.capacity() + " seats)"));
                manualRoomChecks.put(r, cb);
                manualRoomPanel.add(cb);
            }
            manualRoomPanel.revalidate();
            manualRoomPanel.repaint();
        } catch (RuntimeException ex) {
            availabilityLabel.setText("Could not inspect availability: " + ex.getMessage());
            availabilityLabel.setForeground(UITheme.DANGER_HOVER);
        }
    }

    private void runExamAllocation() {
        try {
            Exam selected = (Exam) examSelector.getSelectedItem();
            if (selected == null) {
                throw new exception.ValidationException("Select a scheduled exam first.");
            }
            List<Room> chosenRooms = null;
            if (!autoPickRoomsCheck.isSelected()) {
                chosenRooms = new ArrayList<>();
                for (Map.Entry<Room, JCheckBox> e : manualRoomChecks.entrySet()) {
                    if (e.getValue().isSelected()) chosenRooms.add(e.getKey());
                }
                if (chosenRooms.isEmpty()) {
                    throw new exception.ValidationException("Select at least one free room or enable auto-selection.");
                }
            }
            AllocationService.Result r = service.allocateExam(selected.getExamId(), chosenRooms, null);
            displayResult(
                selected.getSubjectCode() + " (" + selected.getExamDate() + " " + selected.getFormattedTimeRange() + ")",
                r
            );
            updateAvailabilityDisplay();
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private void runDateAllocation() {
        try {
            Exam selected = (Exam) examSelector.getSelectedItem();
            LocalDate date = selected != null && selected.getExamDate() != null
                ? selected.getExamDate()
                : ExamService.parseDate(dateField.getText());
            List<AllocationService.Result> results = service.allocateAllOnDate(date);
            int totalSeated = 0;
            int totalWarnings = 0;
            StringBuilder sb = new StringBuilder();
            sb.append("Allocated ").append(results.size()).append(" exam(s) on ").append(date).append(":\n\n");
            for (AllocationService.Result r : results) {
                totalSeated += r.allocations.size();
                totalWarnings += r.warnings.size();
                if (!r.allocations.isEmpty()) {
                    sb.append("- ").append(r.allocations.get(0).getStudent().getSubjectCode())
                        .append(" (").append(r.allocations.get(0).getSlot()).append("): ")
                        .append(r.allocations.size()).append(" student(s), ")
                        .append(r.invigilators.size()).append(" room(s)\n");
                }
            }
            seatedVal.setText(String.valueOf(totalSeated));
            roomsVal.setText(String.valueOf(results.size()));
            warningsVal.setText(String.valueOf(totalWarnings));
            statusBadge.setText("Saved (" + date + ")");
            statusBadge.setBackground(UITheme.SUCCESS_SOFT);
            statusBadge.setForeground(UITheme.SUCCESS_HOVER);
            output.setText(sb.toString());
            output.setCaretPosition(0);
            updateAvailabilityDisplay();
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private void clearExamAllocation() {
        try {
            Exam selected = (Exam) examSelector.getSelectedItem();
            if (selected == null) {
                throw new exception.ValidationException("Select an exam first.");
            }
            int confirm = JOptionPane.showConfirmDialog(
                this,
                "Clear saved seating and room/invigilator allocation for " + selected + "?",
                "Confirm Clear Exam Allocation",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
            );
            if (confirm != JOptionPane.YES_OPTION) return;

            service.clearExamAllocation(selected.getExamId());
            seatedVal.setText("0");
            roomsVal.setText("0");
            warningsVal.setText("0");
            statusBadge.setText("Cleared");
            statusBadge.setBackground(UITheme.BG_SUBTLE);
            statusBadge.setForeground(UITheme.INK_SECONDARY);
            output.setText("Cleared saved allocation for " + selected + ".");
            updateAvailabilityDisplay();
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private void runAllocation() {
        try {
            LocalDate date = ExamService.parseDate(dateField.getText());
            String slot = (String) slotBox.getSelectedItem();
            AllocationService.Result r = service.allocateSession(date, slot);
            displayResult(date + " " + slot, r);
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private void displayResult(String labelText, AllocationService.Result r) {
        seatedVal.setText(String.valueOf(r.allocations.size()));
        roomsVal.setText(String.valueOf(r.invigilators.size()));
        warningsVal.setText(String.valueOf(r.warnings.size()));
        statusBadge.setText("Saved (" + labelText + ")");
        statusBadge.setBackground(UITheme.SUCCESS_SOFT);
        statusBadge.setForeground(UITheme.SUCCESS_HOVER);

        StringBuilder sb = new StringBuilder();
        sb.append("Allocation saved for ").append(labelText).append("\n");
        sb.append("Students seated : ").append(r.allocations.size()).append("\n");
        sb.append("Rooms used      : ").append(r.invigilators.size()).append("\n\n");
        sb.append("Invigilators:\n");
        for (Map.Entry<Room, Invigilator> e : r.invigilators.entrySet()) {
            sb.append("  ").append(e.getKey().getRoomName()).append(" -> ")
                .append(e.getValue().getName()).append("\n");
        }
        sb.append("\nWarnings: ").append(r.warnings.isEmpty() ? "none" : r.warnings.size()).append("\n");
        for (String w : r.warnings) sb.append("  - ").append(w).append("\n");
        sb.append("\nOpen the Reports tab to inspect the Visual Seating Grid or export CSV.");
        output.setText(sb.toString());
        output.setCaretPosition(0);
    }

    private void clearSession() {
        try {
            LocalDate date = ExamService.parseDate(dateField.getText());
            String slot = (String) slotBox.getSelectedItem();
            int confirm = JOptionPane.showConfirmDialog(
                this,
                "Clear saved seating and invigilators for " + date + " (" + slot + ")?",
                "Confirm Clear Session",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
            );
            if (confirm != JOptionPane.YES_OPTION) return;

            service.clearSession(date, slot);
            seatedVal.setText("0");
            roomsVal.setText("0");
            warningsVal.setText("0");
            statusBadge.setText("Cleared");
            statusBadge.setBackground(UITheme.BG_SUBTLE);
            statusBadge.setForeground(UITheme.INK_SECONDARY);
            output.setText("Saved allocation for " + date + " (" + slot + ") was cleared.");
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private static JLabel createMetricLabel(Color color) {
        JLabel lbl = new JLabel("-");
        lbl.setFont(UITheme.font(Font.BOLD, 22));
        lbl.setForeground(color);
        return lbl;
    }

    private static JPanel buildStatCard(String caption, JLabel valLabel, Color accent) {
        JPanel card = UITheme.createAccentCard(accent, 10, 14);
        JLabel cap = new JLabel(caption);
        cap.setFont(UITheme.font(Font.BOLD, 11));
        cap.setForeground(UITheme.INK_MUTED);
        card.add(valLabel, BorderLayout.CENTER);
        card.add(cap, BorderLayout.SOUTH);
        return card;
    }
}
