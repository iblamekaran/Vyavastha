package ui;

import allocation.ExamScheduler;
import model.Exam;
import model.ExamAssignment;
import model.ExamStatus;
import model.Invigilator;
import model.Room;
import model.Student;
import model.SubjectConfig;
import service.ConflictChecker;
import service.ExamService;
import service.StudentService;
import service.SubjectConfigService;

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
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class ExamPanel extends JPanel {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final ExamService examService = new ExamService();
    private final SubjectConfigService subjectService = new SubjectConfigService();
    private final StudentService studentService = new StudentService();
    private final ConflictChecker conflictChecker = new ConflictChecker();

    private final JLabel headerSummaryPill = UITheme.createPill(
        "0 exams", UITheme.BRAND_SOFT, UITheme.BRAND_HEADER, new Color(199, 210, 254)
    );

    // Tab 1: Subject Durations
    private final JTextField cfgSubjectField = UITheme.styleField(new JTextField(8));
    private final JTextField cfgNameField = UITheme.styleField(new JTextField(16));
    private final JSpinner cfgHoursSpin = UITheme.styleSpinner(new JSpinner(new SpinnerNumberModel(3, 0, 12, 1)));
    private final JSpinner cfgMinutesSpin = UITheme.styleSpinner(new JSpinner(new SpinnerNumberModel(0, 0, 55, 5)));
    private final JPanel subjectChipsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));

    // Tab 1: Manual Exam Form
    private final JComboBox<String> examSubjectBox = UITheme.styleComboBox(new JComboBox<>());
    private final JTextField examDateField = UITheme.styleField(new JTextField("2026-12-10", 10));
    private final JTextField examStartField = UITheme.styleField(new JTextField("09:00", 6));
    private final JSpinner examHoursSpin = UITheme.styleSpinner(new JSpinner(new SpinnerNumberModel(3, 0, 12, 1)));
    private final JSpinner examMinutesSpin = UITheme.styleSpinner(new JSpinner(new SpinnerNumberModel(0, 0, 55, 5)));
    private final JSpinner examBufferSpin = UITheme.styleSpinner(new JSpinner(new SpinnerNumberModel(0, 0, 180, 5)));
    private final JComboBox<ExamStatus> examStatusBox = UITheme.styleComboBox(
        new JComboBox<>(new ExamStatus[]{ExamStatus.DRAFT, ExamStatus.PROPOSED, ExamStatus.APPROVED})
    );
    private final JLabel computedEndPill = UITheme.createPill(
        "End: 12:00 (3h 00m)", UITheme.SUCCESS_SOFT, UITheme.SUCCESS_HOVER, new Color(167, 243, 208)
    );
    private final JButton updateExamBtn = UITheme.createSecondaryButton("Update Selected");
    private int selectedExamId = -1;

    // Tab 1: Table
    private final DefaultTableModel examTableModel = new DefaultTableModel(
        new String[]{"ID", "Subject", "Date", "Start", "End", "Duration", "Buffer", "Status", "Rooms", "Invigilators", "Notes"}, 0
    ) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable examTable = new JTable(examTableModel);
    private final TableRowSorter<DefaultTableModel> examSorter = new TableRowSorter<>(examTableModel);
    private final JTextField filterField = UITheme.styleField(new JTextField(14));

    // Tab 2: Auto-Scheduler
    private final JPanel subjectCheckPanel = new JPanel();
    private final Map<String, JCheckBox> subjectCheckboxes = new LinkedHashMap<>();
    private final JCheckBox respectApprovedCheck = UITheme.styleCheckBox(
        new JCheckBox("Keep APPROVED exams locked", true)
    );
    private final JCheckBox includePendingExamsCheck = UITheme.styleCheckBox(
        new JCheckBox("Re-schedule existing DRAFT/PROPOSED/UNSCHEDULED exams instead of creating duplicates", true)
    );
    private final JTextField autoStartDateField = UITheme.styleField(new JTextField("2026-12-10", 10));
    private final JSpinner autoMaxDaysSpin = UITheme.styleSpinner(new JSpinner(new SpinnerNumberModel(5, 1, 30, 1)));
    private final JTextField autoDayStartField = UITheme.styleField(new JTextField("09:00", 6));
    private final JTextField autoDayEndField = UITheme.styleField(new JTextField("17:00", 6));
    private final JCheckBox enableBreakCheck = UITheme.styleCheckBox(new JCheckBox("Session Gap / Break:", false));
    private final JTextField breakStartField = UITheme.styleField(new JTextField("13:00", 6));
    private final JTextField breakEndField = UITheme.styleField(new JTextField("14:00", 6));
    private final JSpinner autoBufferSpin = UITheme.styleSpinner(new JSpinner(new SpinnerNumberModel(0, 0, 120, 5)));
    private final JComboBox<Integer> autoStepBox = UITheme.styleComboBox(new JComboBox<>(new Integer[]{15, 30, 5, 60}));

    private final DefaultTableModel proposalModel = new DefaultTableModel(
        new String[]{"Subject", "Date", "Start", "End", "Duration", "Buffer", "Rooms", "Invigilators", "Students", "Status"}, 0
    ) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable proposalTable = new JTable(proposalModel);
    private final JTextArea diagnosticsArea = new JTextArea();
    private ExamScheduler.SchedulePlan currentProposal;

    // Tab 3: Timeline
    private final ScheduleTimelinePanel timelinePanel = new ScheduleTimelinePanel();

    public ExamPanel() {
        super(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 14, 20));
        setBackground(UITheme.BG_CANVAS);

        JPanel header = UITheme.createSectionHeader(
            "Exam Scheduling & Duration Management",
            "Configure subject durations, auto-calculate exam intervals, detect overlaps, and run intelligent slot allocation",
            headerSummaryPill
        );

        JTabbedPane innerTabs = new JTabbedPane();
        UITheme.styleTabbedPane(innerTabs);
        innerTabs.addTab("Exams & Duration Setup", buildManualAndDurationTab());
        innerTabs.addTab("Intelligent Auto-Scheduler", buildAutoSchedulerTab());
        innerTabs.addTab("Daily Timeline View", timelinePanel);

        innerTabs.addChangeListener(e -> {
            int idx = innerTabs.getSelectedIndex();
            if (idx == 0) {
                refreshAll();
            } else if (idx == 1) {
                refreshAutoSubjectChecklist();
            } else if (idx == 2) {
                timelinePanel.refreshDatesAndTimeline();
            }
        });

        add(header, BorderLayout.NORTH);
        add(innerTabs, BorderLayout.CENTER);

        refreshAll();
    }

    private JPanel buildManualAndDurationTab() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(UITheme.BG_CANVAS);
        root.setBorder(BorderFactory.createEmptyBorder(10, 2, 2, 2));

        // 1. Subject-wise Duration Card
        JPanel durationCard = UITheme.createCardPanel(10, 14);
        JPanel durationTop = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        durationTop.setOpaque(false);

        JLabel cfgTitle = new JLabel("Subject Duration:");
        cfgTitle.setFont(UITheme.font(Font.BOLD, 12));
        cfgTitle.setForeground(UITheme.BRAND_HEADER);
        JButton saveDurationBtn = UITheme.createSecondaryButton("Save Subject Duration");
        saveDurationBtn.addActionListener(e -> runAction(this::saveSubjectDuration));

        durationTop.add(cfgTitle);
        durationTop.add(label("Code:"));
        durationTop.add(cfgSubjectField);
        durationTop.add(label("Name:"));
        durationTop.add(cfgNameField);
        durationTop.add(label("Hrs:"));
        durationTop.add(cfgHoursSpin);
        durationTop.add(label("Min:"));
        durationTop.add(cfgMinutesSpin);
        durationTop.add(saveDurationBtn);

        subjectChipsPanel.setOpaque(false);
        durationCard.add(durationTop, BorderLayout.NORTH);
        durationCard.add(subjectChipsPanel, BorderLayout.CENTER);

        // 2. Manual Exam Scheduling / Edit Card
        JPanel examFormCard = UITheme.createCardPanel(10, 14);
        examSubjectBox.setEditable(true);
        examSubjectBox.setPreferredSize(new Dimension(115, 32));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        row1.setOpaque(false);
        row1.add(label("Subject:"));
        row1.add(examSubjectBox);
        row1.add(label("Date:"));
        row1.add(examDateField);
        row1.add(label("Start:"));
        row1.add(examStartField);
        row1.add(label("Hrs:"));
        row1.add(examHoursSpin);
        row1.add(label("Min:"));
        row1.add(examMinutesSpin);
        row1.add(label("Buffer (m):"));
        row1.add(examBufferSpin);

        JPanel row2 = new JPanel(new BorderLayout(8, 0));
        row2.setOpaque(false);

        JPanel row2Left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        row2Left.setOpaque(false);
        row2Left.add(computedEndPill);
        row2Left.add(label("Status:"));
        row2Left.add(examStatusBox);

        JPanel row2Right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 3));
        row2Right.setOpaque(false);
        JButton addExamBtn = UITheme.createPrimaryButton("+ Schedule Exam");
        JButton clearFormBtn = UITheme.createSecondaryButton("Clear");
        updateExamBtn.setEnabled(false);

        addExamBtn.addActionListener(e -> runAction(this::addManualExam));
        updateExamBtn.addActionListener(e -> runAction(this::updateManualExam));
        clearFormBtn.addActionListener(e -> clearExamForm());

        row2Right.add(addExamBtn);
        row2Right.add(updateExamBtn);
        row2Right.add(clearFormBtn);

        row2.add(row2Left, BorderLayout.WEST);
        row2.add(row2Right, BorderLayout.EAST);

        examFormCard.add(row1, BorderLayout.NORTH);
        examFormCard.add(row2, BorderLayout.SOUTH);

        JPanel northStack = new JPanel();
        northStack.setOpaque(false);
        northStack.setLayout(new BoxLayout(northStack, BoxLayout.Y_AXIS));
        durationCard.setAlignmentX(LEFT_ALIGNMENT);
        examFormCard.setAlignmentX(LEFT_ALIGNMENT);
        northStack.add(durationCard);
        northStack.add(Box.createVerticalStrut(10));
        northStack.add(examFormCard);

        // 3. Schedule Table Card
        JPanel tableCard = UITheme.createCardPanel(12, 14);
        examTable.setRowSorter(examSorter);
        examTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UITheme.styleTable(examTable, 1);

        JPanel toolbar = new JPanel(new BorderLayout(8, 0));
        toolbar.setOpaque(false);

        JPanel filterGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterGroup.setOpaque(false);
        filterGroup.add(label("Filter:"));
        filterGroup.add(filterField);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        JButton approveBtn = UITheme.createSuccessButton("Approve Selected");
        JButton approveAllBtn = UITheme.createSecondaryButton("Approve All Proposed");
        JButton validateBtn = UITheme.createSecondaryButton("Check Conflicts");
        JButton refreshBtn = UITheme.createSecondaryButton("Refresh");
        JButton deleteBtn = UITheme.createDangerButton("Delete Selected");

        approveBtn.addActionListener(e -> runAction(this::approveSelectedExam));
        approveAllBtn.addActionListener(e -> runAction(this::approveAllProposed));
        validateBtn.addActionListener(e -> runAction(this::validateAllConflicts));
        refreshBtn.addActionListener(e -> runAction(this::refreshAll));
        deleteBtn.addActionListener(e -> runAction(this::deleteSelectedExam));

        actions.add(approveBtn);
        actions.add(approveAllBtn);
        actions.add(validateBtn);
        actions.add(refreshBtn);
        actions.add(deleteBtn);

        toolbar.add(filterGroup, BorderLayout.WEST);
        toolbar.add(actions, BorderLayout.EAST);

        tableCard.add(toolbar, BorderLayout.NORTH);
        tableCard.add(UITheme.styleScrollPane(new JScrollPane(examTable)), BorderLayout.CENTER);

        root.add(northStack, BorderLayout.NORTH);
        root.add(tableCard, BorderLayout.CENTER);

        // Live end-time preview & subject auto-duration binding
        DocumentListener endCalcListener = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateLiveEndPreview(); }
            @Override public void removeUpdate(DocumentEvent e) { updateLiveEndPreview(); }
            @Override public void changedUpdate(DocumentEvent e) { updateLiveEndPreview(); }
        };
        examStartField.getDocument().addDocumentListener(endCalcListener);
        examHoursSpin.addChangeListener(e -> updateLiveEndPreview());
        examMinutesSpin.addChangeListener(e -> updateLiveEndPreview());

        examSubjectBox.addActionListener(e -> {
            if (selectedExamId <= 0 && examSubjectBox.getSelectedItem() != null) {
                String code = examSubjectBox.getSelectedItem().toString().trim().toUpperCase();
                if (!code.isEmpty()) {
                    int mins = subjectService.getDurationMinutes(code);
                    examHoursSpin.setValue(mins / 60);
                    examMinutesSpin.setValue(mins % 60);
                    updateLiveEndPreview();
                }
            }
        });

        filterField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyExamFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyExamFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyExamFilter(); }
        });

        examTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) loadSelectedExamIntoForm();
        });

        return root;
    }

    private JPanel buildAutoSchedulerTab() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(UITheme.BG_CANVAS);
        root.setBorder(BorderFactory.createEmptyBorder(10, 2, 2, 2));

        // Top Config Card
        JPanel configCard = UITheme.createCardPanel(12, 14);
        JPanel splitTop = new JPanel(new GridBagLayout());
        splitTop.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(2, 4, 2, 8);

        // Left: Subject Selection Checklist
        JPanel leftBox = new JPanel(new BorderLayout(6, 6));
        leftBox.setOpaque(false);
        JPanel subHeader = new JPanel(new BorderLayout(6, 0));
        subHeader.setOpaque(false);
        JLabel subLbl = new JLabel("Subjects to Schedule:");
        subLbl.setFont(UITheme.font(Font.BOLD, 12));
        subLbl.setForeground(UITheme.INK_PRIMARY);
        JButton selectAllBtn = UITheme.createSecondaryButton("All");
        selectAllBtn.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        selectAllBtn.addActionListener(e -> subjectCheckboxes.values().forEach(cb -> cb.setSelected(true)));
        subHeader.add(subLbl, BorderLayout.WEST);
        subHeader.add(selectAllBtn, BorderLayout.EAST);

        subjectCheckPanel.setLayout(new BoxLayout(subjectCheckPanel, BoxLayout.Y_AXIS));
        subjectCheckPanel.setBackground(UITheme.BG_SURFACE);
        subjectCheckPanel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        JScrollPane checkScroll = UITheme.styleScrollPane(new JScrollPane(subjectCheckPanel));
        checkScroll.setPreferredSize(new Dimension(280, 125));

        leftBox.add(subHeader, BorderLayout.NORTH);
        leftBox.add(checkScroll, BorderLayout.CENTER);

        // Right: Scheduling Parameters
        JPanel rightParams = new JPanel();
        rightParams.setOpaque(false);
        rightParams.setLayout(new BoxLayout(rightParams, BoxLayout.Y_AXIS));

        JPanel pRow1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        pRow1.setOpaque(false);
        pRow1.add(label("Start Date:"));
        pRow1.add(autoStartDateField);
        pRow1.add(label("Max Days:"));
        pRow1.add(autoMaxDaysSpin);
        pRow1.add(label("Day Start:"));
        pRow1.add(autoDayStartField);
        pRow1.add(label("Day End:"));
        pRow1.add(autoDayEndField);

        JPanel pRow2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 3));
        pRow2.setOpaque(false);
        pRow2.add(enableBreakCheck);
        pRow2.add(breakStartField);
        pRow2.add(label("to"));
        pRow2.add(breakEndField);
        pRow2.add(label("Buffer (min):"));
        pRow2.add(autoBufferSpin);
        pRow2.add(label("Step (min):"));
        pRow2.add(autoStepBox);

        JPanel pRow3 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        pRow3.setOpaque(false);
        pRow3.add(respectApprovedCheck);
        pRow3.add(includePendingExamsCheck);

        JPanel pRow4 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        pRow4.setOpaque(false);
        JButton generateBtn = UITheme.createPrimaryButton("Generate Schedule Proposal");
        JButton adjustBtn = UITheme.createSecondaryButton("Adjust Selected Slot");
        JButton saveDraftBtn = UITheme.createSecondaryButton("Save as Proposed");
        JButton approveCommitBtn = UITheme.createSuccessButton("Approve & Save + Allocate Seats");

        generateBtn.addActionListener(e -> runAction(this::generateAutoProposal));
        adjustBtn.addActionListener(e -> runAction(this::adjustSelectedProposalRow));
        saveDraftBtn.addActionListener(e -> runAction(() -> commitCurrentProposal(ExamStatus.PROPOSED, false)));
        approveCommitBtn.addActionListener(e -> runAction(() -> commitCurrentProposal(ExamStatus.APPROVED, true)));

        pRow4.add(generateBtn);
        pRow4.add(adjustBtn);
        pRow4.add(saveDraftBtn);
        pRow4.add(approveCommitBtn);

        rightParams.add(pRow1);
        rightParams.add(pRow2);
        rightParams.add(pRow3);
        rightParams.add(pRow4);

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.34; gbc.weighty = 1.0;
        splitTop.add(leftBox, gbc);
        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 0.66; gbc.insets = new Insets(2, 8, 2, 2);
        splitTop.add(rightParams, gbc);

        configCard.add(splitTop, BorderLayout.CENTER);

        // Middle: Proposal Review Table
        JPanel proposalCard = UITheme.createCardPanel(10, 14);
        JLabel propTitle = new JLabel("Generated Schedule Proposal (Review & Adjust Before Saving)");
        propTitle.setFont(UITheme.font(Font.BOLD, 13));
        propTitle.setForeground(UITheme.INK_PRIMARY);

        proposalTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UITheme.styleTable(proposalTable, 0);
        JScrollPane propScroll = UITheme.styleScrollPane(new JScrollPane(proposalTable));
        propScroll.setPreferredSize(new Dimension(600, 190));

        proposalCard.add(propTitle, BorderLayout.NORTH);
        proposalCard.add(propScroll, BorderLayout.CENTER);

        // Bottom: Unscheduled Explanations & Verification Diagnostics
        JPanel diagCard = UITheme.createCardPanel(10, 14);
        JLabel diagTitle = new JLabel("Constraint Verification & Unscheduled Exam Explanations");
        diagTitle.setFont(UITheme.font(Font.BOLD, 13));
        diagTitle.setForeground(UITheme.INK_PRIMARY);

        diagnosticsArea.setEditable(false);
        diagnosticsArea.setFont(UITheme.mono(Font.PLAIN, 12));
        diagnosticsArea.setBackground(UITheme.BG_CANVAS);
        diagnosticsArea.setForeground(UITheme.INK_PRIMARY);
        diagnosticsArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        diagnosticsArea.setText("Click 'Generate Schedule Proposal' to automatically place exams using time intervals, durations, rooms, invigilators, and student enrollment checks.");

        JScrollPane diagScroll = UITheme.styleScrollPane(new JScrollPane(diagnosticsArea));
        diagScroll.setPreferredSize(new Dimension(600, 130));

        diagCard.add(diagTitle, BorderLayout.NORTH);
        diagCard.add(diagScroll, BorderLayout.CENTER);

        JPanel centerStack = new JPanel();
        centerStack.setOpaque(false);
        centerStack.setLayout(new BoxLayout(centerStack, BoxLayout.Y_AXIS));
        proposalCard.setAlignmentX(LEFT_ALIGNMENT);
        diagCard.setAlignmentX(LEFT_ALIGNMENT);
        centerStack.add(proposalCard);
        centerStack.add(Box.createVerticalStrut(10));
        centerStack.add(diagCard);

        root.add(configCard, BorderLayout.NORTH);
        root.add(centerStack, BorderLayout.CENTER);

        refreshAutoSubjectChecklist();
        return root;
    }

    private void saveSubjectDuration() {
        String code = cfgSubjectField.getText().trim().toUpperCase();
        String name = cfgNameField.getText().trim();
        int hrs = (Integer) cfgHoursSpin.getValue();
        int mins = (Integer) cfgMinutesSpin.getValue();
        subjectService.save(code, name, hrs, mins);
        cfgSubjectField.setText("");
        cfgNameField.setText("");
        refreshAll();
        examSubjectBox.setSelectedItem(code);
        examHoursSpin.setValue(hrs);
        examMinutesSpin.setValue(mins);
        updateLiveEndPreview();
    }

    private void addManualExam() {
        Object subObj = examSubjectBox.getSelectedItem();
        String subject = subObj == null ? "" : subObj.toString().trim();
        int hrs = (Integer) examHoursSpin.getValue();
        int mins = (Integer) examMinutesSpin.getValue();
        int buf = (Integer) examBufferSpin.getValue();
        ExamStatus status = (ExamStatus) examStatusBox.getSelectedItem();
        examService.addIntervalExam(
            subject, examDateField.getText(), examStartField.getText(),
            hrs, mins, buf, status, "Manually scheduled"
        );
        refreshAll();
    }

    private void updateManualExam() {
        if (selectedExamId <= 0) {
            JOptionPane.showMessageDialog(this, "Select an existing exam row from the table to update.",
                "No Selection", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Object subObj = examSubjectBox.getSelectedItem();
        String subject = subObj == null ? "" : subObj.toString().trim();
        int hrs = (Integer) examHoursSpin.getValue();
        int mins = (Integer) examMinutesSpin.getValue();
        int buf = (Integer) examBufferSpin.getValue();
        ExamStatus status = (ExamStatus) examStatusBox.getSelectedItem();
        examService.updateIntervalExam(
            selectedExamId, subject, examDateField.getText(), examStartField.getText(),
            hrs, mins, buf, status, "Updated by admin"
        );
        clearExamForm();
        refreshAll();
    }

    private void approveSelectedExam() {
        int viewRow = examTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Select an exam row first.", "No Selection",
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int modelRow = examTable.convertRowIndexToModel(viewRow);
        int examId = (Integer) examTableModel.getValueAt(modelRow, 0);
        examService.approveExam(examId);
        refreshAll();
    }

    private void approveAllProposed() {
        int count = examService.approveAllProposed();
        refreshAll();
        JOptionPane.showMessageDialog(
            this,
            count > 0 ? "Approved " + count + " proposed exam(s)." : "No PROPOSED exams awaiting approval.",
            "Approval Complete",
            JOptionPane.INFORMATION_MESSAGE
        );
    }

    private void validateAllConflicts() {
        List<ExamAssignment> all = examService.listAssignments();
        List<Student> students = studentService.list();
        List<String> errors = conflictChecker.findScheduleErrors(all, students, Collections.emptyMap());
        if (errors.isEmpty()) {
            JOptionPane.showMessageDialog(
                this,
                "All " + all.size() + " scheduled exam entries passed conflict verification!\n"
                    + "0 student, room, invigilator, or capacity conflicts detected.",
                "Conflict Verification Passed",
                JOptionPane.INFORMATION_MESSAGE
            );
        } else {
            JOptionPane.showMessageDialog(
                this,
                "Detected " + errors.size() + " conflict(s):\n- " + String.join("\n- ", errors),
                "Schedule Conflicts Detected",
                JOptionPane.WARNING_MESSAGE
            );
        }
    }

    private void deleteSelectedExam() {
        int viewRow = examTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Select an exam row first.", "No Selection",
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
            this,
            "Delete the selected exam and its seat/room allocations?",
            "Confirm Delete",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) return;
        int modelRow = examTable.convertRowIndexToModel(viewRow);
        int examId = (Integer) examTableModel.getValueAt(modelRow, 0);
        examService.delete(examId);
        clearExamForm();
        refreshAll();
    }

    private void loadSelectedExamIntoForm() {
        int viewRow = examTable.getSelectedRow();
        if (viewRow < 0) return;
        int modelRow = examTable.convertRowIndexToModel(viewRow);
        int id = (Integer) examTableModel.getValueAt(modelRow, 0);
        for (Exam ex : examService.list()) {
            if (ex.getExamId() == id) {
                selectedExamId = id;
                examSubjectBox.setSelectedItem(ex.getSubjectCode());
                if (ex.getExamDate() != null) examDateField.setText(ex.getExamDate().toString());
                if (ex.getStartTime() != null) examStartField.setText(ex.getStartTime().format(TIME_FMT));
                examHoursSpin.setValue(ex.getDurationMinutes() / 60);
                examMinutesSpin.setValue(ex.getDurationMinutes() % 60);
                examBufferSpin.setValue(ex.getBufferMinutes());
                examStatusBox.setSelectedItem(ex.getStatus() == ExamStatus.UNSCHEDULED ? ExamStatus.DRAFT : ex.getStatus());
                updateExamBtn.setEnabled(true);
                updateLiveEndPreview();
                break;
            }
        }
    }

    private void clearExamForm() {
        selectedExamId = -1;
        updateExamBtn.setEnabled(false);
        examTable.clearSelection();
        updateLiveEndPreview();
    }

    private void updateLiveEndPreview() {
        try {
            LocalTime start = ExamService.parseTime(examStartField.getText());
            int hrs = (Integer) examHoursSpin.getValue();
            int mins = (Integer) examMinutesSpin.getValue();
            int total = ExamService.validateDuration(hrs, mins);
            LocalTime end = Exam.calculateEndTime(start, total);
            computedEndPill.setText("End: " + end.format(TIME_FMT) + " (" + SubjectConfig.formatDuration(total) + ")");
            computedEndPill.setBackground(UITheme.SUCCESS_SOFT);
            computedEndPill.setForeground(UITheme.SUCCESS_HOVER);
        } catch (RuntimeException ex) {
            computedEndPill.setText("End: " + ex.getMessage());
            computedEndPill.setBackground(UITheme.DANGER_SOFT);
            computedEndPill.setForeground(UITheme.DANGER_HOVER);
        }
    }

    private void refreshAll() {
        refreshSubjectChips();
        refreshExamTable();
        refreshAutoSubjectChecklist();
    }

    private void refreshSubjectChips() {
        subjectChipsPanel.removeAll();
        List<SubjectConfig> configs = subjectService.list();
        Object curSub = examSubjectBox.getSelectedItem();
        examSubjectBox.removeAllItems();
        for (String code : subjectService.getAllKnownSubjectCodes()) {
            examSubjectBox.addItem(code);
        }
        if (curSub != null && !curSub.toString().isBlank()) {
            examSubjectBox.setSelectedItem(curSub.toString());
        }

        if (configs.isEmpty()) {
            JLabel empty = new JLabel("No subject durations configured yet (default 3h 00m).");
            empty.setForeground(UITheme.INK_MUTED);
            subjectChipsPanel.add(empty);
        } else {
            for (SubjectConfig cfg : configs) {
                SubjectColors.Palette p = SubjectColors.forSubject(cfg.getSubjectCode());
                JLabel chip = UITheme.createPill(
                    cfg.getSubjectCode() + ": " + cfg.formattedDuration(),
                    p.background, p.foreground, p.border
                );
                chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                chip.setToolTipText((cfg.getSubjectName().isEmpty() ? cfg.getSubjectCode() : cfg.getSubjectName())
                    + " — click to load duration");
                chip.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        cfgSubjectField.setText(cfg.getSubjectCode());
                        cfgNameField.setText(cfg.getSubjectName());
                        cfgHoursSpin.setValue(cfg.getHoursPart());
                        cfgMinutesSpin.setValue(cfg.getMinutesPart());
                        if (selectedExamId <= 0) {
                            examSubjectBox.setSelectedItem(cfg.getSubjectCode());
                            examHoursSpin.setValue(cfg.getHoursPart());
                            examMinutesSpin.setValue(cfg.getMinutesPart());
                            updateLiveEndPreview();
                        }
                    }
                });
                subjectChipsPanel.add(chip);
            }
        }
        subjectChipsPanel.revalidate();
        subjectChipsPanel.repaint();
    }

    private void refreshExamTable() {
        List<ExamAssignment> assignments = examService.listAssignments();
        examTableModel.setRowCount(0);
        int scheduledCount = 0;
        int unscheduledCount = 0;
        for (ExamAssignment ea : assignments) {
            Exam ex = ea.getExam();
            if (ex.isScheduled()) scheduledCount++;
            if (ex.getStatus() == ExamStatus.UNSCHEDULED) unscheduledCount++;

            List<String> roomNames = new ArrayList<>();
            for (Room r : ea.getRooms()) roomNames.add(r.getRoomName());
            List<String> invNames = new ArrayList<>();
            for (Invigilator inv : ea.getInvigilators().values()) invNames.add(inv.getName());

            examTableModel.addRow(new Object[]{
                ex.getExamId(),
                ex.getSubjectCode(),
                ex.getExamDate() == null ? "-" : ex.getExamDate().toString(),
                ex.getStartTime() == null ? "-" : ex.getStartTime().format(TIME_FMT),
                ex.getEndTime() == null ? "-" : ex.getEndTime().format(TIME_FMT),
                ex.getFormattedDuration(),
                ex.getBufferMinutes() + "m",
                ex.getStatus().name(),
                roomNames.isEmpty() ? "-" : String.join(", ", roomNames),
                invNames.isEmpty() ? "-" : String.join(", ", invNames),
                ex.getScheduleNotes()
            });
        }
        headerSummaryPill.setText(scheduledCount + " scheduled  |  " + unscheduledCount + " unscheduled");
    }

    private void applyExamFilter() {
        String text = filterField.getText().trim();
        if (text.isEmpty()) {
            examSorter.setRowFilter(null);
        } else {
            examSorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text)));
        }
    }

    private void refreshAutoSubjectChecklist() {
        Map<String, Boolean> prevStates = new LinkedHashMap<>();
        for (Map.Entry<String, JCheckBox> e : subjectCheckboxes.entrySet()) {
            prevStates.put(e.getKey(), e.getValue().isSelected());
        }
        subjectCheckPanel.removeAll();
        subjectCheckboxes.clear();

        List<String> codes = subjectService.getAllKnownSubjectCodes();
        if (codes.isEmpty()) {
            JLabel empty = new JLabel("No subjects registered yet.");
            empty.setForeground(UITheme.INK_MUTED);
            subjectCheckPanel.add(empty);
        } else {
            for (String code : codes) {
                int mins = subjectService.getDurationMinutes(code);
                int stCount = studentService.filterBySubject(code).size();
                boolean selected = prevStates.getOrDefault(code, true);
                JCheckBox cb = UITheme.styleCheckBox(new JCheckBox(
                    code + "  (" + SubjectConfig.formatDuration(mins) + ", " + stCount + " students)",
                    selected
                ));
                subjectCheckboxes.put(code, cb);
                subjectCheckPanel.add(cb);
            }
        }
        subjectCheckPanel.revalidate();
        subjectCheckPanel.repaint();
    }

    private void generateAutoProposal() {
        LocalDate startDate = ExamService.parseDate(autoStartDateField.getText());
        int maxDays = (Integer) autoMaxDaysSpin.getValue();
        LocalTime dayStart = ExamService.parseTime(autoDayStartField.getText());
        LocalTime dayEnd = ExamService.parseTime(autoDayEndField.getText());
        LocalTime bStart = enableBreakCheck.isSelected() ? ExamService.parseTime(breakStartField.getText()) : null;
        LocalTime bEnd = enableBreakCheck.isSelected() ? ExamService.parseTime(breakEndField.getText()) : null;
        int bufferMin = (Integer) autoBufferSpin.getValue();
        int stepMin = (Integer) autoStepBox.getSelectedItem();
        boolean respectApproved = respectApprovedCheck.isSelected();

        List<String> selectedSubjects = new ArrayList<>();
        for (Map.Entry<String, JCheckBox> e : subjectCheckboxes.entrySet()) {
            if (e.getValue().isSelected()) selectedSubjects.add(e.getKey());
        }
        if (selectedSubjects.isEmpty()) {
            throw new exception.ValidationException("Check at least one subject to schedule.");
        }

        List<Exam> existingExams = examService.list();
        Map<String, Exam> reusableBySubject = new LinkedHashMap<>();
        if (includePendingExamsCheck.isSelected()) {
            for (Exam ex : existingExams) {
                if (respectApproved && ex.getStatus() == ExamStatus.APPROVED && ex.isScheduled()) continue;
                reusableBySubject.putIfAbsent(ex.getSubjectCode(), ex);
            }
        }

        List<Exam> targets = new ArrayList<>();
        for (String code : selectedSubjects) {
            int mins = subjectService.getDurationMinutes(code);
            Exam reusable = reusableBySubject.get(code);
            if (reusable != null) {
                targets.add(new Exam(
                    reusable.getExamId(), code, reusable.getExamDate(), reusable.getSlot(),
                    reusable.getStartTime(), reusable.getEndTime(), mins, bufferMin,
                    reusable.getStatus(), reusable.getScheduleNotes()
                ));
            } else {
                // Skip creating duplicate if APPROVED exam already exists for this subject when respectApproved is true
                boolean hasApproved = existingExams.stream().anyMatch(
                    ex -> ex.getSubjectCode().equals(code) && ex.getStatus() == ExamStatus.APPROVED && ex.isScheduled()
                );
                if (respectApproved && hasApproved) {
                    Exam approved = existingExams.stream()
                        .filter(ex -> ex.getSubjectCode().equals(code) && ex.getStatus() == ExamStatus.APPROVED)
                        .findFirst().orElse(null);
                    if (approved != null) targets.add(approved);
                } else {
                    targets.add(new Exam(0, code, null, "PROPOSED", null, null, mins, bufferMin, ExamStatus.DRAFT, ""));
                }
            }
        }

        ExamScheduler.ScheduleConfig cfg = new ExamScheduler.ScheduleConfig(
            startDate, maxDays, dayStart, dayEnd, bStart, bEnd, bufferMin, stepMin, respectApproved
        );
        ExamService.ProposalResult res = examService.generateProposal(cfg, targets);
        currentProposal = res.plan;
        renderProposal(res);
    }

    private void renderProposal(ExamService.ProposalResult res) {
        proposalModel.setRowCount(0);
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Student s : studentService.list()) {
            for (String code : s.getEnrolledSubjects()) counts.merge(code, 1, Integer::sum);
        }

        for (ExamScheduler.ScheduledItem item : res.plan.scheduled) {
            Exam ex = item.exam;
            List<String> rNames = new ArrayList<>();
            for (Room r : item.rooms) rNames.add(r.getRoomName());
            List<String> iNames = new ArrayList<>();
            for (Invigilator inv : item.invigilators.values()) iNames.add(inv.getName());
            proposalModel.addRow(new Object[]{
                ex.getSubjectCode(),
                ex.getExamDate(),
                ex.getStartTime().format(TIME_FMT),
                ex.getEndTime().format(TIME_FMT),
                ex.getFormattedDuration(),
                ex.getBufferMinutes() + "m",
                String.join(", ", rNames),
                String.join(", ", iNames),
                counts.getOrDefault(ex.getSubjectCode(), 0),
                ex.getStatus().name()
            });
        }

        StringBuilder diag = new StringBuilder();
        diag.append("Scheduled: ").append(res.plan.scheduled.size())
            .append("   |   Unscheduled: ").append(res.plan.unscheduled.size()).append("\n");
        if (res.verificationErrors.isEmpty()) {
            diag.append("ConflictChecker Verification: PASSED (0 overlapping student, room, invigilator, or capacity conflicts)\n");
        } else {
            diag.append("ConflictChecker Verification Errors:\n");
            for (String err : res.verificationErrors) diag.append("  [ERROR] ").append(err).append("\n");
        }
        if (!res.plan.unscheduled.isEmpty()) {
            diag.append("\nUnscheduled Exam Explanations:\n");
            for (ExamScheduler.UnscheduledItem u : res.plan.unscheduled) {
                diag.append("  * ").append(u.exam.getSubjectCode())
                    .append(" (").append(u.exam.getFormattedDuration()).append("): ")
                    .append(String.join(" ; ", u.reasons)).append("\n");
            }
        }
        diagnosticsArea.setText(diag.toString());
        diagnosticsArea.setCaretPosition(0);
    }

    private void adjustSelectedProposalRow() {
        if (currentProposal == null || currentProposal.scheduled.isEmpty()) {
            throw new exception.ValidationException("Generate a schedule proposal first.");
        }
        int row = proposalTable.getSelectedRow();
        if (row < 0) {
            throw new exception.ValidationException("Select a scheduled row in the proposal table first.");
        }
        ExamScheduler.ScheduledItem target = currentProposal.scheduled.get(row);
        JTextField dField = new JTextField(target.exam.getExamDate().toString(), 10);
        JTextField sField = new JTextField(target.exam.getStartTime().format(TIME_FMT), 6);
        JSpinner hSpin = new JSpinner(new SpinnerNumberModel(target.exam.getDurationMinutes() / 60, 0, 12, 1));
        JSpinner mSpin = new JSpinner(new SpinnerNumberModel(target.exam.getDurationMinutes() % 60, 0, 55, 5));

        JPanel dlg = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        dlg.add(new JLabel("Date:")); dlg.add(dField);
        dlg.add(new JLabel("Start:")); dlg.add(sField);
        dlg.add(new JLabel("Hrs:")); dlg.add(hSpin);
        dlg.add(new JLabel("Min:")); dlg.add(mSpin);

        int res = JOptionPane.showConfirmDialog(
            this, dlg, "Adjust Proposed Slot: " + target.exam.getSubjectCode(),
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE
        );
        if (res != JOptionPane.OK_OPTION) return;

        LocalDate newDate = ExamService.parseDate(dField.getText());
        LocalTime newStart = ExamService.parseTime(sField.getText());
        int newDur = ExamService.validateDuration((Integer) hSpin.getValue(), (Integer) mSpin.getValue());
        Exam adjustedExam = target.exam.withScheduling(
            newDate, newStart, newDur, target.exam.getBufferMinutes(),
            ExamStatus.PROPOSED, "Manually adjusted in proposal"
        );

        List<model.Allocation> retaggedAllocs = new ArrayList<>(target.allocations.size());
        for (model.Allocation a : target.allocations) {
            retaggedAllocs.add(new model.Allocation(
                adjustedExam.getExamId() > 0 ? adjustedExam.getExamId() : null,
                newDate, adjustedExam.getSlot(), a.getStudent(), a.getSeat()
            ));
        }

        List<ExamScheduler.ScheduledItem> updatedList = new ArrayList<>(currentProposal.scheduled);
        updatedList.set(row, new ExamScheduler.ScheduledItem(
            adjustedExam, target.rooms, target.invigilators, retaggedAllocs, target.warnings
        ));
        currentProposal = new ExamScheduler.SchedulePlan(
            updatedList, currentProposal.unscheduled, currentProposal.notes
        );

        // Re-verify full proposal with ConflictChecker
        List<ExamAssignment> board = new ArrayList<>();
        for (ExamScheduler.ScheduledItem item : updatedList) board.add(item.toAssignment());
        List<String> errors = conflictChecker.findScheduleErrors(board, studentService.list(), Collections.emptyMap());
        renderProposal(new ExamService.ProposalResult(currentProposal, errors));
    }

    private void commitCurrentProposal(ExamStatus status, boolean saveSeats) {
        if (currentProposal == null) {
            throw new exception.ValidationException("Generate a schedule proposal first.");
        }
        List<ExamAssignment> board = new ArrayList<>();
        for (ExamScheduler.ScheduledItem item : currentProposal.scheduled) board.add(item.toAssignment());
        List<String> errors = conflictChecker.findScheduleErrors(board, studentService.list(), Collections.emptyMap());
        if (!errors.isEmpty()) {
            throw new exception.ValidationException("Cannot save proposal due to conflicts:\n- "
                + String.join("\n- ", errors));
        }

        examService.commitProposal(currentProposal, status, saveSeats);
        refreshAll();
        timelinePanel.refreshDatesAndTimeline();
        JOptionPane.showMessageDialog(
            this,
            "Saved " + currentProposal.scheduled.size() + " scheduled exam(s) as " + status
                + (saveSeats ? " with seat and invigilator allocations." : ".")
                + (currentProposal.unscheduled.isEmpty() ? "" : "\n" + currentProposal.unscheduled.size()
                    + " unscheduled exam(s) recorded with failure reasons."),
            "Schedule Saved",
            JOptionPane.INFORMATION_MESSAGE
        );
    }

    private void runAction(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private static JLabel label(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(UITheme.font(Font.BOLD, 12));
        lbl.setForeground(UITheme.INK_SECONDARY);
        return lbl;
    }
}
