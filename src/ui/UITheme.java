package ui;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Shared design tokens, rounded cards, buttons, inputs, and table/tab styling for Swing panels.
 */
final class UITheme {
    static final Color BG_CANVAS = new Color(248, 250, 252);
    static final Color BG_SURFACE = Color.WHITE;
    static final Color BG_SUBTLE = new Color(241, 245, 249);
    static final Color BORDER = new Color(226, 232, 240);
    static final Color BORDER_STRONG = new Color(203, 213, 225);

    static final Color INK_PRIMARY = new Color(15, 23, 42);
    static final Color INK_SECONDARY = new Color(51, 65, 85);
    static final Color INK_MUTED = new Color(100, 116, 139);

    static final Color BRAND_DARK = new Color(30, 27, 75);
    static final Color BRAND_HEADER = new Color(49, 46, 129);
    static final Color BRAND = new Color(79, 70, 229);
    static final Color BRAND_HOVER = new Color(67, 56, 202);
    static final Color BRAND_SOFT = new Color(238, 242, 255);

    static final Color SUCCESS = new Color(5, 150, 105);
    static final Color SUCCESS_HOVER = new Color(4, 120, 87);
    static final Color SUCCESS_SOFT = new Color(209, 250, 229);

    static final Color DANGER = new Color(220, 38, 38);
    static final Color DANGER_HOVER = new Color(185, 28, 28);
    static final Color DANGER_SOFT = new Color(254, 242, 242);

    static final Color WARNING = new Color(217, 119, 6);
    static final Color WARNING_SOFT = new Color(254, 243, 199);

    static final Color HIGHLIGHT_BG = new Color(254, 240, 138);
    static final Color HIGHLIGHT_BORDER = new Color(202, 138, 4);

    private static final String SANS_FAMILY = resolveFontFamily(
        new String[]{"Segoe UI", "Inter", "SF Pro Text"}, Font.SANS_SERIF
    );
    private static final String MONO_FAMILY = resolveFontFamily(
        new String[]{"Consolas", "Cascadia Mono", "JetBrains Mono"}, Font.MONOSPACED
    );

    private UITheme() {}

    private static String resolveFontFamily(String[] preferred, String fallback) {
        Set<String> available = new HashSet<>(Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()
        ));
        for (String name : preferred) {
            if (available.contains(name)) return name;
        }
        return fallback;
    }

    static Font font(int style, int size) {
        return new Font(SANS_FAMILY, style, size);
    }

    static Font mono(int style, int size) {
        return new Font(MONO_FAMILY, style, size);
    }

    static void configureDefaults() {
        Font base = font(Font.PLAIN, 13);
        UIManager.put("Label.font", base);
        UIManager.put("Button.font", font(Font.BOLD, 12));
        UIManager.put("TextField.font", base);
        UIManager.put("ComboBox.font", base);
        UIManager.put("Table.font", base);
        UIManager.put("TableHeader.font", font(Font.BOLD, 12));
        UIManager.put("TabbedPane.font", font(Font.BOLD, 13));
        UIManager.put("OptionPane.messageFont", base);
        UIManager.put("OptionPane.buttonFont", font(Font.BOLD, 12));
    }

    static JPanel createCardPanel(int padV, int padH) {
        return new RoundedPanel(12, BG_SURFACE, BORDER, padV, padH);
    }

    static JPanel createAccentCard(Color accentColor, int padV, int padH) {
        RoundedPanel card = new RoundedPanel(12, BG_SURFACE, BORDER, padV, padH);
        card.setLeftAccent(accentColor);
        return card;
    }

    static JPanel createSectionHeader(String titleText, String subtitleText, JComponent rightComponent) {
        JPanel header = new JPanel(new BorderLayout(12, 4));
        header.setOpaque(false);

        JPanel textCol = new JPanel(new BorderLayout(0, 2));
        textCol.setOpaque(false);

        JLabel title = new JLabel(titleText);
        title.setFont(font(Font.BOLD, 18));
        title.setForeground(INK_PRIMARY);

        JLabel subtitle = new JLabel(subtitleText);
        subtitle.setFont(font(Font.PLAIN, 12));
        subtitle.setForeground(INK_MUTED);

        textCol.add(title, BorderLayout.NORTH);
        textCol.add(subtitle, BorderLayout.SOUTH);
        header.add(textCol, BorderLayout.CENTER);
        if (rightComponent != null) {
            JPanel rightWrap = new JPanel(new java.awt.GridBagLayout());
            rightWrap.setOpaque(false);
            rightWrap.add(rightComponent);
            header.add(rightWrap, BorderLayout.EAST);
        }
        return header;
    }

    static JButton createPrimaryButton(String text) {
        return new StyledButton(text, BRAND, BRAND_HOVER, BRAND, Color.WHITE);
    }

    static JButton createSuccessButton(String text) {
        return new StyledButton(text, SUCCESS, SUCCESS_HOVER, SUCCESS, Color.WHITE);
    }

    static JButton createSecondaryButton(String text) {
        return new StyledButton(text, BG_SURFACE, BG_SUBTLE, BORDER_STRONG, INK_SECONDARY);
    }

    static JButton createDangerButton(String text) {
        return new StyledButton(text, DANGER_SOFT, new Color(254, 226, 226), new Color(252, 165, 165), DANGER_HOVER);
    }

    static JTextField styleField(JTextField field) {
        field.setFont(font(Font.PLAIN, 13));
        field.setForeground(INK_PRIMARY);
        field.setBackground(BG_SURFACE);
        field.setCaretColor(BRAND);
        field.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(BORDER_STRONG, 1),
            BorderFactory.createEmptyBorder(6, 9, 6, 9)
        ));
        return field;
    }

    static <T> JComboBox<T> styleComboBox(JComboBox<T> box) {
        box.setFont(font(Font.PLAIN, 13));
        box.setForeground(INK_PRIMARY);
        box.setBackground(BG_SURFACE);
        box.setPreferredSize(new Dimension(Math.max(130, box.getPreferredSize().width), 32));
        box.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                return lbl;
            }
        });
        return box;
    }

    static JSpinner styleSpinner(JSpinner spinner) {
        spinner.setFont(font(Font.PLAIN, 13));
        spinner.setBorder(BorderFactory.createLineBorder(BORDER_STRONG, 1));
        spinner.setPreferredSize(new Dimension(Math.max(66, spinner.getPreferredSize().width), 32));
        JComponent editor = spinner.getEditor();
        if (editor instanceof JSpinner.DefaultEditor) {
            JTextField tf = ((JSpinner.DefaultEditor) editor).getTextField();
            tf.setFont(font(Font.PLAIN, 13));
            tf.setForeground(INK_PRIMARY);
            tf.setBackground(BG_SURFACE);
            tf.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        }
        return spinner;
    }

    static JCheckBox styleCheckBox(JCheckBox box) {
        box.setOpaque(false);
        box.setFont(font(Font.PLAIN, 12));
        box.setForeground(INK_PRIMARY);
        return box;
    }

    static JLabel createPill(String text, Color bg, Color fg, Color border) {
        JLabel pill = new JLabel(text);
        pill.setOpaque(true);
        pill.setBackground(bg);
        pill.setForeground(fg);
        pill.setFont(font(Font.BOLD, 11));
        pill.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(border, 1),
            BorderFactory.createEmptyBorder(4, 10, 4, 10)
        ));
        return pill;
    }

    static JScrollPane styleScrollPane(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createLineBorder(BORDER, 1));
        scroll.getViewport().setBackground(BG_SURFACE);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getHorizontalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    static void styleTable(JTable table, int subjectColumnIndex) {
        table.setFont(font(Font.PLAIN, 13));
        table.setForeground(INK_PRIMARY);
        table.setBackground(BG_SURFACE);
        table.setRowHeight(34);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(BORDER);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(BRAND_SOFT);
        table.setSelectionForeground(BRAND_DARK);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(font(Font.BOLD, 12));
        header.setForeground(INK_SECONDARY);
        header.setBackground(BG_SUBTLE);
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 36));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, value, false, false, row, col);
                lbl.setBackground(BG_SUBTLE);
                lbl.setForeground(INK_SECONDARY);
                lbl.setFont(font(Font.BOLD, 12));
                lbl.setHorizontalAlignment(SwingConstants.LEFT);
                lbl.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_STRONG),
                    BorderFactory.createEmptyBorder(0, 12, 0, 12)
                ));
                return lbl;
            }
        });

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, value, isSelected, false, row, col);
                lbl.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                if (isSelected) {
                    lbl.setBackground(BRAND_SOFT);
                    lbl.setForeground(BRAND_DARK);
                } else {
                    lbl.setBackground((row % 2 == 0) ? BG_SURFACE : BG_CANVAS);
                    lbl.setForeground(INK_PRIMARY);
                }

                if (col == subjectColumnIndex && value != null) {
                    SubjectColors.Palette p = SubjectColors.forSubject(value.toString());
                    lbl.setFont(font(Font.BOLD, 12));
                    if (!isSelected) {
                        lbl.setForeground(p.foreground);
                    }
                } else {
                    lbl.setFont(font(Font.PLAIN, 13));
                }
                return lbl;
            }
        });
    }

    static void styleTabbedPane(JTabbedPane tabs) {
        tabs.setFont(font(Font.BOLD, 13));
        tabs.setForeground(INK_MUTED);
        tabs.setBackground(BG_SURFACE);
        tabs.setOpaque(true);
        tabs.setBorder(BorderFactory.createEmptyBorder());
        tabs.setUI(new ModernTabbedPaneUI());
    }

    static final class RoundedPanel extends JPanel {
        private final int radius;
        private final Color fillColor;
        private final Color borderColor;
        private Color leftAccent;

        RoundedPanel(int radius, Color fillColor, Color borderColor, int padV, int padH) {
            super(new BorderLayout(10, 10));
            this.radius = radius;
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(padV, padH, padV, padH));
        }

        void setLeftAccent(Color leftAccent) {
            this.leftAccent = leftAccent;
            Border current = getBorder();
            Insets in = current != null ? current.getBorderInsets(this) : new Insets(12, 14, 12, 14);
            setBorder(BorderFactory.createEmptyBorder(in.top, in.left + 4, in.bottom, in.right));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g2.setColor(fillColor);
            g2.fillRoundRect(0, 0, w - 1, h - 1, radius, radius);
            if (leftAccent != null) {
                g2.setColor(leftAccent);
                g2.fillRoundRect(0, 0, 6, h - 1, 6, 6);
                g2.fillRect(3, 0, 3, h - 1);
            }
            g2.setColor(borderColor);
            g2.drawRoundRect(0, 0, w - 1, h - 1, radius, radius);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class StyledButton extends JButton {
        private final Color normalBg;
        private final Color hoverBg;
        private final Color borderColor;
        private boolean hovered;

        StyledButton(String text, Color normalBg, Color hoverBg, Color borderColor, Color fg) {
            super(text);
            this.normalBg = normalBg;
            this.hoverBg = hoverBg;
            this.borderColor = borderColor;
            setForeground(fg);
            setFont(font(Font.BOLD, 12));
            setFocusPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setBorderPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = !isEnabled() ? BG_SUBTLE : (getModel().isPressed() ? hoverBg.darker() : (hovered ? hoverBg : normalBg));
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
            g2.setColor(borderColor);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class ModernTabbedPaneUI extends BasicTabbedPaneUI {
        @Override
        protected void installDefaults() {
            super.installDefaults();
            tabInsets = new Insets(10, 16, 10, 16);
            selectedTabPadInsets = new Insets(0, 0, 0, 0);
            tabAreaInsets = new Insets(0, 14, 0, 14);
            contentBorderInsets = new Insets(1, 0, 0, 0);
        }

        @Override
        protected void paintTabArea(Graphics g, int tabPlacement, int selectedIndex) {
            g.setColor(BG_SURFACE);
            int areaHeight = calculateTabAreaHeight(tabPlacement, runCount, maxTabHeight);
            g.fillRect(0, 0, tabPane.getWidth(), areaHeight);
            g.setColor(BORDER);
            g.fillRect(0, areaHeight - 1, tabPane.getWidth(), 1);
            super.paintTabArea(g, tabPlacement, selectedIndex);
        }

        @Override
        protected void paintTabBackground(Graphics g, int tabPlacement, int tabIndex,
                                          int x, int y, int w, int h, boolean isSelected) {
            if (isSelected) {
                g.setColor(BRAND_SOFT);
                g.fillRect(x + 2, y + 4, w - 4, h - 7);
            }
        }

        @Override
        protected void paintTabBorder(Graphics g, int tabPlacement, int tabIndex,
                                      int x, int y, int w, int h, boolean isSelected) {
            if (isSelected) {
                g.setColor(BRAND);
                g.fillRect(x + 2, y + h - 3, w - 4, 3);
            }
        }

        @Override
        protected void paintText(Graphics g, int tabPlacement, Font font, FontMetrics metrics,
                                 int tabIndex, String title, Rectangle textRect, boolean isSelected) {
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(font(isSelected ? Font.BOLD : Font.PLAIN, 13));
            g2.setColor(isSelected ? BRAND_HEADER : INK_MUTED);
            g2.drawString(title, textRect.x, textRect.y + metrics.getAscent());
        }

        @Override
        protected void paintFocusIndicator(Graphics g, int tabPlacement, Rectangle[] rects,
                                           int tabIndex, Rectangle iconRect, Rectangle textRect, boolean isSelected) {
            // Omit dotted focus ring around tab title
        }

        @Override
        protected void paintContentBorder(Graphics g, int tabPlacement, int selectedIndex) {
            // Content uses BG_CANVAS without default beveled Swing frame border
        }
    }
}
