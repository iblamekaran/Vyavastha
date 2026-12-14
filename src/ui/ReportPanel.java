package ui;

import model.Allocation;
import model.Exam;
import model.Room;
import model.Student;
import service.ExamService;
import service.ReportService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class ReportPanel extends JPanel {
    private final ReportService service = new ReportService();
    private final ExamService examService = new ExamService();

    private final JComboBox<Exam> examBox = UITheme.styleComboBox(new JComboBox<>());
    private final JTextField dateField = UITheme.styleField(new JTextField("2026-12-10", 10));
    private final JComboBox<String> slotBox = UITheme.styleComboBox(
        new JComboBox<>(ExamService.SLOTS.toArray(new String[0]))
    );
    private final JTextField searchField = UITheme.styleField(new JTextField(14));
    private final JPanel visualContainer = new JPanel();
    private final JTextArea chart = new JTextArea();

    private ReportService.SessionReport currentReport;

    public ReportPanel() {
        super(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        setBackground(UITheme.BG_CANVAS);

        JPanel header = UITheme.createSectionHeader(
            "Seating Charts & Reports",
            "Inspect room-by-room seat maps by scheduled exam or session, search students, or export UTF-8 CSV",
            null
        );

        examBox.setPreferredSize(new Dimension(360, 32));
        JButton refreshExamsBtn = UITheme.createSecondaryButton("Refresh");
        JButton showExamButton = UITheme.createPrimaryButton("Show Exam Chart");
        JButton csvExamButton = UITheme.createSuccessButton("Export Exam CSV");

        JButton showButton = UITheme.createSecondaryButton("Show Session Chart");
        JButton csvButton = UITheme.createSecondaryButton("Export Session CSV");

        JPanel controlsCard = UITheme.createCardPanel(10, 14);
        JPanel examRow = new JPanel(new BorderLayout(8, 0));
        examRow.setOpaque(false);

        JPanel examLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        examLeft.setOpaque(false);
        JLabel exLbl = new JLabel("Scheduled Exam:");
        exLbl.setFont(UITheme.font(Font.BOLD, 12));
        exLbl.setForeground(UITheme.INK_SECONDARY);
        examLeft.add(exLbl);
        examLeft.add(examBox);
        examLeft.add(refreshExamsBtn);
        examLeft.add(showExamButton);
        examLeft.add(csvExamButton);

        JPanel rightSearch = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightSearch.setOpaque(false);
        JLabel findLbl = new JLabel("Find Student:");
        findLbl.setFont(UITheme.font(Font.BOLD, 12));
        findLbl.setForeground(UITheme.INK_SECONDARY);
        rightSearch.add(findLbl);
        rightSearch.add(searchField);

        examRow.add(examLeft, BorderLayout.CENTER);
        examRow.add(rightSearch, BorderLayout.EAST);

        JPanel legacyRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        legacyRow.setOpaque(false);
        JLabel dateLbl = new JLabel("Legacy Session  |  Date:");
        dateLbl.setFont(UITheme.font(Font.BOLD, 12));
        dateLbl.setForeground(UITheme.INK_MUTED);
        JLabel slotLbl = new JLabel("Slot:");
        slotLbl.setFont(UITheme.font(Font.BOLD, 12));
        slotLbl.setForeground(UITheme.INK_MUTED);
        legacyRow.add(dateLbl);
        legacyRow.add(dateField);
        legacyRow.add(slotLbl);
        legacyRow.add(slotBox);
        legacyRow.add(showButton);
        legacyRow.add(csvButton);

        controlsCard.add(examRow, BorderLayout.NORTH);
        controlsCard.add(legacyRow, BorderLayout.SOUTH);

        JPanel northStack = new JPanel();
        northStack.setOpaque(false);
        northStack.setLayout(new BoxLayout(northStack, BoxLayout.Y_AXIS));
        header.setAlignmentX(LEFT_ALIGNMENT);
        controlsCard.setAlignmentX(LEFT_ALIGNMENT);
        northStack.add(header);
        northStack.add(Box.createVerticalStrut(12));
        northStack.add(controlsCard);

        visualContainer.setLayout(new BoxLayout(visualContainer, BoxLayout.Y_AXIS));
        visualContainer.setBackground(UITheme.BG_CANVAS);
        visualContainer.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        showPlaceholder("Pick a scheduled exam (or legacy session) above, then press 'Show Exam Chart'.");

        chart.setEditable(false);
        chart.setFont(UITheme.mono(Font.PLAIN, 13));
        chart.setForeground(UITheme.INK_PRIMARY);
        chart.setBackground(UITheme.BG_SURFACE);
        chart.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JTabbedPane views = new JTabbedPane();
        UITheme.styleTabbedPane(views);

        JPanel visualWrapper = new JPanel(new BorderLayout());
        visualWrapper.setBackground(UITheme.BG_CANVAS);
        visualWrapper.add(visualContainer, BorderLayout.NORTH);
        JScrollPane visualScroll = UITheme.styleScrollPane(new JScrollPane(visualWrapper));
        visualScroll.getViewport().setBackground(UITheme.BG_CANVAS);

        views.addTab("Visual Seating Grid", visualScroll);
        views.addTab("Text Seating Chart", UITheme.styleScrollPane(new JScrollPane(chart)));

        JPanel contentCard = UITheme.createCardPanel(0, 0);
        contentCard.add(views, BorderLayout.CENTER);

        add(northStack, BorderLayout.NORTH);
        add(contentCard, BorderLayout.CENTER);

        refreshExamsBtn.addActionListener(e -> refreshExams());
        showExamButton.addActionListener(e -> loadExamReport());
        csvExamButton.addActionListener(e -> exportExamCsv());
        showButton.addActionListener(e -> loadReport());
        csvButton.addActionListener(e -> exportSessionCsv());

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { renderVisualGrid(); }
            @Override public void removeUpdate(DocumentEvent e) { renderVisualGrid(); }
            @Override public void changedUpdate(DocumentEvent e) { renderVisualGrid(); }
        });

        refreshExams();
    }

    public final void refreshExams() {
        try {
            Exam prev = (Exam) examBox.getSelectedItem();
            int prevId = prev == null ? -1 : prev.getExamId();
            examBox.removeAllItems();
            for (Exam e : examService.list()) {
                if (e.isScheduled()) examBox.addItem(e);
            }
            if (prevId > 0) {
                for (int i = 0; i < examBox.getItemCount(); i++) {
                    if (examBox.getItemAt(i).getExamId() == prevId) {
                        examBox.setSelectedIndex(i);
                        break;
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Leave empty if DB unreachable on startup
        }
    }

    private void loadExamReport() {
        try {
            Exam selected = (Exam) examBox.getSelectedItem();
            if (selected == null) {
                throw new exception.ValidationException("Select a scheduled exam first.");
            }
            currentReport = service.getExamReport(selected.getExamId());
            chart.setText(service.formatSeatingChart(currentReport));
            chart.setCaretPosition(0);
            renderVisualGrid();
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private void exportExamCsv() {
        try {
            Exam selected = (Exam) examBox.getSelectedItem();
            if (selected == null) {
                throw new exception.ValidationException("Select a scheduled exam first.");
            }
            Path file = service.exportExamCsv(selected.getExamId());
            JOptionPane.showMessageDialog(
                this,
                "Exported UTF-8 CSV to:\n" + file.toAbsolutePath(),
                "CSV Exported",
                JOptionPane.INFORMATION_MESSAGE
            );
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private void loadReport() {
        try {
            LocalDate date = ExamService.parseDate(dateField.getText());
            String slot = (String) slotBox.getSelectedItem();
            currentReport = service.getSessionReport(date, slot);
            chart.setText(service.formatSeatingChart(currentReport));
            chart.setCaretPosition(0);
            renderVisualGrid();
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private void exportSessionCsv() {
        try {
            LocalDate date = ExamService.parseDate(dateField.getText());
            Path file = service.exportCsv(date, (String) slotBox.getSelectedItem());
            JOptionPane.showMessageDialog(
                this,
                "Exported UTF-8 CSV to:\n" + file.toAbsolutePath(),
                "CSV Exported",
                JOptionPane.INFORMATION_MESSAGE
            );
        } catch (RuntimeException ex) {
            FormTablePanel.report(this, ex);
        }
    }

    private void renderVisualGrid() {
        if (currentReport == null) return;
        visualContainer.removeAll();
        String query = searchField.getText().trim().toLowerCase();

        JPanel metaBar = UITheme.createCardPanel(10, 14);
        metaBar.setAlignmentX(LEFT_ALIGNMENT);

        String headerText;
        if (currentReport.exam != null) {
            Exam ex = currentReport.exam;
            headerText = "Exam: " + ex.getSubjectCode() + " | " + ex.getExamDate() + " ("
                + ex.getFormattedTimeRange() + ", " + ex.getFormattedDuration() + ")   |   "
                + "Seated: " + currentReport.totalSeated + "   |   Rooms: " + currentReport.byRoom.size();
        } else {
            headerText = "Session: " + currentReport.date + " (" + currentReport.slot + ")   |   "
                + "Students Seated: " + currentReport.totalSeated + "   |   "
                + "Rooms Used: " + currentReport.byRoom.size();
        }

        JLabel summary = new JLabel(headerText);
        summary.setFont(UITheme.font(Font.BOLD, 13));
        summary.setForeground(UITheme.INK_PRIMARY);
        summary.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));
        metaBar.add(summary, BorderLayout.CENTER);

        Set<String> subjects = new TreeSet<>();
        for (List<Allocation> list : currentReport.byRoom.values()) {
            for (Allocation a : list) subjects.add(a.getStudent().getSubjectCode());
        }
        JPanel legend = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        legend.setOpaque(false);
        for (String sub : subjects) {
            SubjectColors.Palette p = SubjectColors.forSubject(sub);
            legend.add(UITheme.createPill(sub, p.background, p.foreground, p.border));
        }
        metaBar.add(legend, BorderLayout.EAST);

        visualContainer.add(metaBar);
        visualContainer.add(Box.createVerticalStrut(12));

        for (Map.Entry<Room, List<Allocation>> entry : currentReport.byRoom.entrySet()) {
            Room room = entry.getKey();
            String invigilator = currentReport.invigilators.getOrDefault(room.getRoomId(), "(Unassigned)");
            visualContainer.add(buildRoomBoard(room, entry.getValue(), invigilator, query));
            visualContainer.add(Box.createVerticalStrut(14));
        }

        visualContainer.revalidate();
        visualContainer.repaint();
    }

    private JPanel buildRoomBoard(Room room, List<Allocation> allocations, String invigilator, String query) {
        JPanel board = UITheme.createCardPanel(14, 16);
        board.setAlignmentX(LEFT_ALIGNMENT);

        JPanel boardHeader = new JPanel(new BorderLayout(8, 0));
        boardHeader.setOpaque(false);
        JLabel roomTitle = new JLabel(room.getRoomName() + "  [" + room.getRows() + " x "
            + room.getCols() + "  |  " + room.capacity() + " seats]");
        roomTitle.setFont(UITheme.font(Font.BOLD, 15));
        roomTitle.setForeground(UITheme.INK_PRIMARY);

        JLabel invLabel = UITheme.createPill(
            "Invigilator: " + invigilator,
            new Color(224, 242, 254),
            new Color(3, 105, 161),
            new Color(186, 230, 253)
        );
        invLabel.setFont(UITheme.font(Font.BOLD, 12));

        boardHeader.add(roomTitle, BorderLayout.WEST);
        boardHeader.add(invLabel, BorderLayout.EAST);

        JLabel deskBanner = new JLabel("FRONT OF ROOM / TEACHER'S DESK", SwingConstants.CENTER);
        deskBanner.setOpaque(true);
        deskBanner.setBackground(UITheme.BG_SUBTLE);
        deskBanner.setForeground(UITheme.INK_SECONDARY);
        deskBanner.setFont(UITheme.font(Font.BOLD, 11));
        deskBanner.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UITheme.BORDER_STRONG),
            BorderFactory.createEmptyBorder(6, 12, 6, 12)
        ));

        JPanel topWrap = new JPanel();
        topWrap.setOpaque(false);
        topWrap.setLayout(new BoxLayout(topWrap, BoxLayout.Y_AXIS));
        boardHeader.setAlignmentX(LEFT_ALIGNMENT);
        deskBanner.setAlignmentX(LEFT_ALIGNMENT);
        deskBanner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        topWrap.add(boardHeader);
        topWrap.add(Box.createVerticalStrut(10));
        topWrap.add(deskBanner);

        Allocation[][] matrix = new Allocation[room.getRows()][room.getCols()];
        for (Allocation a : allocations) {
            int r = a.getSeat().getRow() - 1;
            int c = a.getSeat().getCol() - 1;
            if (r >= 0 && r < room.getRows() && c >= 0 && c < room.getCols()) {
                matrix[r][c] = a;
            }
        }

        JPanel grid = new JPanel(new GridLayout(room.getRows(), room.getCols(), 10, 10));
        grid.setOpaque(false);
        for (int r = 0; r < room.getRows(); r++) {
            for (int c = 0; c < room.getCols(); c++) {
                grid.add(buildSeatCard(r + 1, c + 1, matrix[r][c], query));
            }
        }

        board.add(topWrap, BorderLayout.NORTH);
        board.add(grid, BorderLayout.CENTER);
        return board;
    }

    private JPanel buildSeatCard(int row, int col, Allocation allocation, String query) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        String coordText = "R" + row + "C" + col;

        if (allocation == null) {
            card.setBackground(UITheme.BG_CANVAS);
            card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createDashedBorder(UITheme.BORDER_STRONG),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)
            ));
            JLabel coord = new JLabel(coordText);
            coord.setFont(UITheme.font(Font.BOLD, 11));
            coord.setForeground(UITheme.INK_MUTED);
            JLabel empty = new JLabel("Empty Seat");
            empty.setFont(UITheme.font(Font.ITALIC, 11));
            empty.setForeground(UITheme.INK_MUTED);
            card.add(coord);
            card.add(Box.createVerticalStrut(4));
            card.add(empty);
            return card;
        }

        Student student = allocation.getStudent();
        SubjectColors.Palette palette = SubjectColors.forSubject(student.getSubjectCode());
        boolean match = !query.isEmpty() && (
            student.getName().toLowerCase().contains(query) ||
            String.valueOf(student.getRollNo()).contains(query) ||
            student.getSubjectCode().toLowerCase().contains(query)
        );

        card.setBackground(match ? UITheme.HIGHLIGHT_BG : UITheme.BG_SURFACE);
        Color outerBorder = match ? UITheme.HIGHLIGHT_BORDER : UITheme.BORDER_STRONG;
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(outerBorder, match ? 2 : 1),
                BorderFactory.createMatteBorder(0, 4, 0, 0, palette.foreground)
            ),
            BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JLabel coord = new JLabel(coordText);
        coord.setFont(UITheme.font(Font.BOLD, 11));
        coord.setForeground(UITheme.INK_MUTED);
        coord.setAlignmentX(LEFT_ALIGNMENT);
        coord.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));

        JLabel name = new JLabel(student.getName());
        name.setFont(UITheme.font(Font.BOLD, 13));
        name.setForeground(UITheme.INK_PRIMARY);
        name.setAlignmentX(LEFT_ALIGNMENT);
        name.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));

        JLabel roll = new JLabel("Roll #" + student.getRollNo());
        roll.setFont(UITheme.font(Font.PLAIN, 11));
        roll.setForeground(UITheme.INK_SECONDARY);
        roll.setAlignmentX(LEFT_ALIGNMENT);
        roll.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));

        JLabel subject = UITheme.createPill(
            student.getSubjectCode(),
            palette.background,
            palette.foreground,
            palette.border
        );
        subject.setAlignmentX(LEFT_ALIGNMENT);

        card.add(coord);
        card.add(Box.createVerticalStrut(3));
        card.add(name);
        card.add(roll);
        card.add(Box.createVerticalStrut(6));
        card.add(subject);
        return card;
    }

    private void showPlaceholder(String message) {
        visualContainer.removeAll();
        JPanel emptyCard = UITheme.createCardPanel(24, 24);
        emptyCard.setAlignmentX(LEFT_ALIGNMENT);
        JLabel label = new JLabel(message, SwingConstants.CENTER);
        label.setFont(UITheme.font(Font.PLAIN, 13));
        label.setForeground(UITheme.INK_MUTED);
        emptyCard.add(label, BorderLayout.CENTER);
        visualContainer.add(emptyCard);
    }
}
