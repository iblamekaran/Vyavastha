package ui;

import model.Allocation;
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

public class ReportPanel extends JPanel {
    private final ReportService service = new ReportService();
    private final JTextField dateField = new JTextField("2026-12-10", 10);
    private final JComboBox<String> slotBox =
        new JComboBox<>(ExamService.SLOTS.toArray(new String[0]));
    private final JTextField searchField = new JTextField(14);
    private final JPanel visualContainer = new JPanel();
    private final JTextArea chart = new JTextArea();

    private ReportService.SessionReport currentReport;

    public ReportPanel() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JButton showButton = new JButton("Show seating chart");
        JButton csvButton = new JButton("Export CSV");

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        top.add(new JLabel("Date (yyyy-MM-dd):"));
        top.add(dateField);
        top.add(new JLabel("Slot:"));
        top.add(slotBox);
        top.add(showButton);
        top.add(csvButton);
        top.add(new JLabel("  Find student:"));
        top.add(searchField);

        visualContainer.setLayout(new BoxLayout(visualContainer, BoxLayout.Y_AXIS));
        visualContainer.setBackground(new Color(248, 250, 252));
        visualContainer.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        showPlaceholder("Pick a date and slot, then press 'Show seating chart'.");

        chart.setEditable(false);
        chart.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));

        JTabbedPane views = new JTabbedPane();
        JPanel visualWrapper = new JPanel(new BorderLayout());
        visualWrapper.setBackground(new Color(248, 250, 252));
        visualWrapper.add(visualContainer, BorderLayout.NORTH);
        JScrollPane visualScroll = new JScrollPane(visualWrapper);
        visualScroll.getVerticalScrollBar().setUnitIncrement(16);
        views.addTab("Visual Seating Grid", visualScroll);
        views.addTab("Text Seating Chart", new JScrollPane(chart));

        add(top, BorderLayout.NORTH);
        add(views, BorderLayout.CENTER);

        showButton.addActionListener(e -> loadReport());

        csvButton.addActionListener(e -> {
            try {
                LocalDate date = ExamService.parseDate(dateField.getText());
                Path file = service.exportCsv(date, (String) slotBox.getSelectedItem());
                JOptionPane.showMessageDialog(this, "Saved to " + file.toAbsolutePath());
            } catch (RuntimeException ex) {
                FormTablePanel.report(this, ex);
            }
        });

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { renderVisualGrid(); }
            @Override public void removeUpdate(DocumentEvent e) { renderVisualGrid(); }
            @Override public void changedUpdate(DocumentEvent e) { renderVisualGrid(); }
        });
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

    private void renderVisualGrid() {
        if (currentReport == null) return;
        visualContainer.removeAll();
        String query = searchField.getText().trim().toLowerCase();

        JLabel summary = new JLabel("Session: " + currentReport.date + " (" + currentReport.slot
            + ")  |  Students Seated: " + currentReport.totalSeated
            + "  |  Rooms Used: " + currentReport.byRoom.size());
        summary.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        summary.setForeground(new Color(30, 41, 59));
        summary.setAlignmentX(LEFT_ALIGNMENT);
        visualContainer.add(summary);
        visualContainer.add(Box.createVerticalStrut(10));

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
        JPanel board = new JPanel(new BorderLayout(8, 10));
        board.setBackground(Color.WHITE);
        board.setAlignmentX(LEFT_ALIGNMENT);
        board.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(203, 213, 225), 1),
            BorderFactory.createEmptyBorder(12, 14, 14, 14)
        ));

        JPanel boardHeader = new JPanel(new BorderLayout());
        boardHeader.setOpaque(false);
        JLabel roomTitle = new JLabel(room.getRoomName() + "  [" + room.getRows() + "x"
            + room.getCols() + " | " + room.capacity() + " seats]");
        roomTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        roomTitle.setForeground(new Color(15, 23, 42));

        JLabel invLabel = new JLabel("Invigilator: " + invigilator);
        invLabel.setOpaque(true);
        invLabel.setBackground(new Color(224, 242, 254));
        invLabel.setForeground(new Color(3, 105, 161));
        invLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        invLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));

        boardHeader.add(roomTitle, BorderLayout.WEST);
        boardHeader.add(invLabel, BorderLayout.EAST);

        JLabel deskBanner = new JLabel("FRONT OF ROOM / TEACHER'S DESK", SwingConstants.CENTER);
        deskBanner.setOpaque(true);
        deskBanner.setBackground(new Color(241, 245, 249));
        deskBanner.setForeground(new Color(71, 85, 105));
        deskBanner.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        deskBanner.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(203, 213, 225)),
            BorderFactory.createEmptyBorder(5, 12, 5, 12)
        ));

        JPanel topWrap = new JPanel();
        topWrap.setOpaque(false);
        topWrap.setLayout(new BoxLayout(topWrap, BoxLayout.Y_AXIS));
        boardHeader.setAlignmentX(LEFT_ALIGNMENT);
        deskBanner.setAlignmentX(LEFT_ALIGNMENT);
        deskBanner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        topWrap.add(boardHeader);
        topWrap.add(Box.createVerticalStrut(8));
        topWrap.add(deskBanner);

        Allocation[][] matrix = new Allocation[room.getRows()][room.getCols()];
        for (Allocation a : allocations) {
            int r = a.getSeat().getRow() - 1;
            int c = a.getSeat().getCol() - 1;
            if (r >= 0 && r < room.getRows() && c >= 0 && c < room.getCols()) {
                matrix[r][c] = a;
            }
        }

        JPanel grid = new JPanel(new GridLayout(room.getRows(), room.getCols(), 8, 8));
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
            card.setBackground(new Color(248, 250, 252));
            card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createDashedBorder(new Color(203, 213, 225)),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
            ));
            JLabel coord = new JLabel(coordText);
            coord.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
            coord.setForeground(new Color(148, 163, 184));
            JLabel empty = new JLabel("Empty Seat");
            empty.setFont(new Font(Font.SANS_SERIF, Font.ITALIC, 11));
            empty.setForeground(new Color(148, 163, 184));
            card.add(coord);
            card.add(Box.createVerticalStrut(4));
            card.add(empty);
            return card;
        }

        Student student = allocation.getStudent();
        SubjectColors.Palette palette = SubjectColors.forSubject(student.getSubjectCode());
        boolean match = !query.isEmpty() && (
            student.getName().toLowerCase().contains(query) ||
            String.valueOf(student.getRollNo()).contains(query)
        );

        card.setBackground(match ? new Color(254, 240, 138) : Color.WHITE);
        Color outerBorder = match ? new Color(202, 138, 4) : new Color(203, 213, 225);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(outerBorder, match ? 2 : 1),
                BorderFactory.createMatteBorder(0, 4, 0, 0, palette.foreground)
            ),
            BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));

        JLabel coord = new JLabel(coordText);
        coord.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        coord.setForeground(new Color(100, 116, 139));

        JLabel name = new JLabel(student.getName());
        name.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        name.setForeground(new Color(15, 23, 42));

        JLabel roll = new JLabel("Roll #" + student.getRollNo());
        roll.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        roll.setForeground(new Color(71, 85, 105));

        JLabel subject = new JLabel(" " + student.getSubjectCode() + " ");
        subject.setOpaque(true);
        subject.setBackground(palette.background);
        subject.setForeground(palette.foreground);
        subject.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        subject.setBorder(BorderFactory.createLineBorder(palette.border));

        card.add(coord);
        card.add(Box.createVerticalStrut(3));
        card.add(name);
        card.add(roll);
        card.add(Box.createVerticalStrut(5));
        card.add(subject);
        return card;
    }

    private void showPlaceholder(String message) {
        visualContainer.removeAll();
        JLabel label = new JLabel(message);
        label.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        label.setForeground(new Color(100, 116, 139));
        visualContainer.add(label);
    }
}
