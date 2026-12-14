package ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

public class DashboardFrame extends JFrame {
    public DashboardFrame() {
        super("Vyavastha - Exam Seating & Invigilation Management");
        UITheme.configureDefaults();
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1160, 760);
        setMinimumSize(new Dimension(980, 660));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UITheme.BG_CANVAS);

        JTabbedPane tabs = new JTabbedPane();
        UITheme.styleTabbedPane(tabs);

        OverviewPanel overviewPanel = new OverviewPanel(tabs::setSelectedIndex);
        ExamPanel examPanel = new ExamPanel();
        AllocationPanel allocationPanel = new AllocationPanel();
        ReportPanel reportPanel = new ReportPanel();

        tabs.addTab("Overview", overviewPanel);
        tabs.addTab("Students", new StudentPanel());
        tabs.addTab("Rooms", new RoomPanel());
        tabs.addTab("Exams", examPanel);
        tabs.addTab("Invigilators", new InvigilatorPanel());
        tabs.addTab("Allocation", allocationPanel);
        tabs.addTab("Reports", reportPanel);

        tabs.addChangeListener(e -> {
            if (tabs.getSelectedComponent() == overviewPanel) {
                overviewPanel.refresh();
            } else if (tabs.getSelectedComponent() == allocationPanel) {
                allocationPanel.refreshExams();
            } else if (tabs.getSelectedComponent() == reportPanel) {
                reportPanel.refreshExams();
            }
        });

        add(buildTopHeader(), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
    }

    private JPanel buildTopHeader() {
        JPanel banner = new JPanel(new BorderLayout(12, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                GradientPaint gp = new GradientPaint(
                    0, 0, UITheme.BRAND_DARK,
                    getWidth(), 0, UITheme.BRAND_HEADER
                );
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        banner.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));

        JPanel titleStack = new JPanel();
        titleStack.setOpaque(false);
        titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("VYAVASTHA");
        title.setForeground(Color.WHITE);
        title.setFont(UITheme.font(Font.BOLD, 19));

        JLabel subtitle = new JLabel("Intelligent Examination Seating & Invigilation Management System");
        subtitle.setForeground(new Color(199, 210, 254));
        subtitle.setFont(UITheme.font(Font.PLAIN, 12));

        titleStack.add(title);
        titleStack.add(Box.createVerticalStrut(2));
        titleStack.add(subtitle);

        JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 6));
        rightWrap.setOpaque(false);
        JLabel stackBadge = UITheme.createPill(
            "Java Swing  |  JDBC  |  MySQL 8.0",
            new Color(67, 56, 202),
            new Color(224, 231, 255),
            new Color(129, 140, 248)
        );
        rightWrap.add(stackBadge);

        banner.add(titleStack, BorderLayout.WEST);
        banner.add(rightWrap, BorderLayout.EAST);
        return banner;
    }
}
