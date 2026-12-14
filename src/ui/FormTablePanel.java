package ui;

import exception.AllocationException;
import exception.ValidationException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.regex.Pattern;

public abstract class FormTablePanel extends JPanel {
    protected final DefaultTableModel model;
    protected final JTable table;
    private final TableRowSorter<DefaultTableModel> sorter;
    private final JPanel formFields = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
    private final JTextField filterField = UITheme.styleField(new JTextField(16));
    private final JLabel countBadge = UITheme.createPill(
        "0 records", UITheme.BRAND_SOFT, UITheme.BRAND_HEADER, new java.awt.Color(199, 210, 254)
    );
    private final JPanel actionGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));

    protected FormTablePanel(String[] columns) {
        this("Records", "Manage entries", columns, -1);
    }

    protected FormTablePanel(String title, String subtitle, String[] columns, int subjectColumnIndex) {
        super(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        setBackground(UITheme.BG_CANVAS);

        model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        table = new JTable(model);
        sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UITheme.styleTable(table, subjectColumnIndex);

        JButton addButton = UITheme.createPrimaryButton("+ Add Record");
        JButton deleteButton = UITheme.createDangerButton("Delete Selected");
        JButton refreshButton = UITheme.createSecondaryButton("Refresh");

        addButton.addActionListener(e -> run(this::onAdd));
        deleteButton.addActionListener(e -> {
            int viewRow = table.getSelectedRow();
            if (viewRow < 0) {
                JOptionPane.showMessageDialog(this, "Select a row first.", "No Selection",
                    JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete the selected record?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
            );
            if (confirm == JOptionPane.YES_OPTION) {
                int modelRow = table.convertRowIndexToModel(viewRow);
                run(() -> onDelete(modelRow));
            }
        });
        refreshButton.addActionListener(e -> run(this::loadData));

        filterField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });

        // Header
        JPanel header = UITheme.createSectionHeader(title, subtitle, countBadge);

        // Add Form Card
        JPanel formCard = UITheme.createCardPanel(12, 16);
        formFields.setOpaque(false);
        JPanel addBtnWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        addBtnWrap.setOpaque(false);
        addBtnWrap.add(addButton);
        formCard.add(formFields, BorderLayout.CENTER);
        formCard.add(addBtnWrap, BorderLayout.EAST);

        // Top stack (Header + Form Card)
        JPanel northStack = new JPanel();
        northStack.setOpaque(false);
        northStack.setLayout(new BoxLayout(northStack, BoxLayout.Y_AXIS));
        header.setAlignmentX(LEFT_ALIGNMENT);
        formCard.setAlignmentX(LEFT_ALIGNMENT);
        northStack.add(header);
        northStack.add(Box.createVerticalStrut(12));
        northStack.add(formCard);

        // Table Card
        JPanel tableCard = UITheme.createCardPanel(14, 16);
        JPanel tableToolbar = new JPanel(new BorderLayout(10, 0));
        tableToolbar.setOpaque(false);

        JPanel filterGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterGroup.setOpaque(false);
        JLabel filterLbl = new JLabel("Filter:");
        filterLbl.setFont(UITheme.font(Font.BOLD, 12));
        filterLbl.setForeground(UITheme.INK_SECONDARY);
        filterGroup.add(filterLbl);
        filterGroup.add(filterField);

        actionGroup.setOpaque(false);
        actionGroup.add(refreshButton);
        actionGroup.add(deleteButton);

        tableToolbar.add(filterGroup, BorderLayout.WEST);
        tableToolbar.add(actionGroup, BorderLayout.EAST);

        JScrollPane scroll = UITheme.styleScrollPane(new JScrollPane(table));
        tableCard.add(tableToolbar, BorderLayout.NORTH);
        tableCard.add(scroll, BorderLayout.CENTER);

        add(northStack, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);
    }

    protected void addToolbarButton(JButton button) {
        actionGroup.add(button, 0);
    }

    protected void addField(String label, JComponent input) {
        if (input instanceof JTextField) {
            JTextField tf = (JTextField) input;
            UITheme.styleField(tf);
            tf.addActionListener(e -> run(this::onAdd));
        } else if (input instanceof JComboBox) {
            UITheme.styleComboBox((JComboBox<?>) input);
        }
        JLabel lbl = new JLabel(label);
        lbl.setFont(UITheme.font(Font.BOLD, 12));
        lbl.setForeground(UITheme.INK_SECONDARY);
        formFields.add(lbl);
        formFields.add(input);
    }

    protected abstract void onAdd();
    protected abstract void onDelete(int tableRow);
    protected abstract void loadData();

    protected void run(Runnable action) {
        try {
            action.run();
            updateCount();
        } catch (RuntimeException ex) {
            report(this, ex);
        }
    }

    private void applyFilter() {
        String text = filterField.getText().trim();
        if (text.isEmpty()) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text)));
        }
        updateCount();
    }

    private void updateCount() {
        int total = model.getRowCount();
        int shown = table.getRowCount();
        if (shown == total) {
            countBadge.setText(total + (total == 1 ? " record" : " records"));
        } else {
            countBadge.setText(shown + " of " + total + " shown");
        }
    }

    public static void report(Component parent, RuntimeException ex) {
        if (ex instanceof ValidationException || ex instanceof AllocationException) {
            JOptionPane.showMessageDialog(parent, ex.getMessage(), "Please Check",
                JOptionPane.WARNING_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(parent, ex.getMessage(), "Error",
                JOptionPane.ERROR_MESSAGE);
        }
    }
}
