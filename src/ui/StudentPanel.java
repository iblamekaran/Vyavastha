package ui;

import exception.ValidationException;
import model.Student;
import service.StudentService;

import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JTextField;

public class StudentPanel extends FormTablePanel {
    private final StudentService service = new StudentService();
    private final JTextField rollField = new JTextField(8);
    private final JTextField nameField = new JTextField(14);
    private final JTextField subjectField = new JTextField(14);

    public StudentPanel() {
        super(
            "Student Directory",
            "Register students with roll numbers and one or more enrolled subjects (comma-separated, e.g. DBMS, JAVA)",
            new String[]{"Roll No", "Name", "Enrolled Subjects"},
            2
        );
        subjectField.setToolTipText("Single or comma-separated subjects, e.g. DBMS or DBMS, JAVA");
        addField("Roll No:", rollField);
        addField("Name:", nameField);
        addField("Subject(s):", subjectField);

        JButton editSubjectsBtn = UITheme.createSecondaryButton("Edit Subjects");
        editSubjectsBtn.addActionListener(e -> run(this::onEditSubjects));
        addToolbarButton(editSubjectsBtn);

        run(this::loadData);
    }

    @Override
    protected void onAdd() {
        int roll;
        try {
            roll = Integer.parseInt(rollField.getText().trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("Roll number must be a number");
        }
        service.add(roll, nameField.getText(), subjectField.getText());
        rollField.setText("");
        nameField.setText("");
        loadData();
    }

    private void onEditSubjects() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Select a student row first.", "No Selection",
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        int roll = (Integer) model.getValueAt(modelRow, 0);
        String studentName = String.valueOf(model.getValueAt(modelRow, 1));
        String current = String.valueOf(model.getValueAt(modelRow, 2));

        String updated = JOptionPane.showInputDialog(
            this,
            "Enrolled subjects for " + roll + " - " + studentName + " (comma-separated):",
            current
        );
        if (updated == null) return;
        service.updateEnrollments(roll, updated);
        loadData();
    }

    @Override
    protected void onDelete(int row) {
        service.delete((Integer) model.getValueAt(row, 0));
        loadData();
    }

    @Override
    protected void loadData() {
        model.setRowCount(0);
        for (Student s : service.list()) {
            String subjectsText = String.join(", ", s.getEnrolledSubjects());
            model.addRow(new Object[]{s.getRollNo(), s.getName(), subjectsText});
        }
    }
}
