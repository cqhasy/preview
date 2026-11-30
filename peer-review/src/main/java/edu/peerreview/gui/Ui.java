package edu.peerreview.gui;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.DefaultListCellRenderer;
import javax.swing.table.JTableHeader;
import net.miginfocom.swing.MigLayout;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * 设计系统（第 7 章 GUI 设计规范）。参考 Adobe Spectrum 与 Vercel Geist：
 * <ul>
 *   <li>中性灰阶 + 单一强调蓝，状态色只用于状态；</li>
 *   <li>8px 间距栅格（S1=4, S2=8, S3=12, S4=16, S6=24）；</li>
 *   <li>字号层级：H1 20 / H2 16 / 正文 14 / 辅助 12；</li>
 *   <li>卡片：白底、1px 浅边、8px 圆角；按钮 / 标签统一圆角与内边距。</li>
 * </ul>
 * 所有面板只通过本类创建组件，保证全局一致。
 */
public final class Ui {

    // ---------- 颜色令牌 ----------
    static final Color BG = hex("#F7F7F8");
    static final Color SURFACE = Color.WHITE;
    static final Color BORDER = hex("#E4E4E7");
    static final Color BORDER_STRONG = hex("#D4D4D8");
    public static final Color TEXT = hex("#18181B");
    static final Color MUTED = hex("#71717A");
    public static final Color ACCENT = hex("#2563EB");
    static final Color ACCENT_HOVER = hex("#1D4ED8");
    public static final Color ACCENT_SOFT = hex("#EFF4FF");
    static final Color SUCCESS = hex("#15803D");
    static final Color SUCCESS_SOFT = hex("#ECFDF3");
    static final Color WARN = hex("#B45309");
    static final Color WARN_SOFT = hex("#FFFBEB");
    static final Color DANGER = hex("#DC2626");
    static final Color DANGER_SOFT = hex("#FEF2F2");
    static final Color PURPLE = hex("#6D28D9");
    static final Color PURPLE_SOFT = hex("#F5F3FF");

    // ---------- 间距 ----------
    static final int S1 = 4, S2 = 8, S3 = 12, S4 = 16, S6 = 24, S8 = 32;
    static final int RADIUS = 8;
    static final int NAV_WIDTH = 232;

    private Ui() {}

    static Color hex(String s) { return Color.decode(s); }

    // ---------- 字体 ----------
    static Font base() {
        Font f = UIManager.getFont("Label.font");
        return f == null ? new Font(Font.SANS_SERIF, Font.PLAIN, 14) : f;
    }

    public static Font font(float size, int style) { return base().deriveFont(style, size); }

    static JLabel h1(String text) { return label(text, 20f, Font.BOLD, TEXT); }
    static JLabel h2(String text) { return label(text, 16f, Font.BOLD, TEXT); }
    static JLabel body(String text) { return label(text, 14f, Font.PLAIN, TEXT); }
    static JLabel muted(String text) { return label(text, 12.5f, Font.PLAIN, MUTED); }

    static JLabel label(String text, float size, int style, Color color) {
        JLabel l = new JLabel(text == null ? "" : text);
        l.setFont(font(size, style));
        l.setForeground(color);
        return l;
    }

    // ---------- 按钮 ----------
    static JButton primary(String text, Icon icon) {
        JButton b = new JButton(text, icon);
        b.setBackground(ACCENT);
        b.setForeground(Color.WHITE);
        b.setFont(font(14f, Font.BOLD));
        b.setFocusable(false);
        b.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(S2, S4, S2, S4));
        return b;
    }

    static JButton button(String text, Icon icon) {
        JButton b = new JButton(text, icon);
        b.setFont(font(14f, Font.PLAIN));
        b.setFocusable(false);
        b.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(S2, S3, S2, S3));
        return b;
    }

    static JButton danger(String text, Icon icon) {
        JButton b = button(text, icon);
        b.setForeground(DANGER);
        return b;
    }

    static JButton iconButton(String icon, String tooltip) {
        JButton b = new JButton(Icons.get(icon, MUTED));
        b.setToolTipText(tooltip);
        b.setFocusable(false);
        b.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(S2, S2, S2, S2));
        b.putClientProperty("JButton.buttonType", "toolBarButton");
        return b;
    }

    // ---------- 容器 ----------
    static JPanel row(JComponent... cs) {
        JPanel p = new JPanel(new MigLayout("insets 0, gap " + S2 + ", aligny center", "", ""));
        p.setOpaque(false);
        for (JComponent c : cs) p.add(c);
        return p;
    }

    static JPanel column(JComponent... cs) {
        JPanel p = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy " + S2, "[grow,fill]"));
        p.setOpaque(false);
        for (JComponent c : cs) {
            p.add(c);
        }
        return p;
    }

    static JPanel glue() {
        JPanel g = new JPanel();
        g.setOpaque(false);
        return g;
    }

    /** 页头：标题 + 说明（左），操作按钮（右）。 */
    static JPanel pageHeader(String title, String subtitle, JComponent... actions) {
        JPanel p = new JPanel(new MigLayout("insets " + S4 + " " + S6 + " " + S3 + " " + S6 + ", fillx",
                "[grow,fill][][]", "[][]"));
        p.setOpaque(false);
        JPanel texts = new JPanel(new MigLayout("insets 0, wrap 1, gapy " + S1, "[grow,fill]"));
        texts.setOpaque(false);
        texts.add(h1(title));
        texts.add(muted(subtitle));
        p.add(texts, "cell 0 0, span 2 1, growx");
        if (actions.length > 0) {
            JPanel bar = new JPanel(new MigLayout("insets 0, gap " + S2 + ", aligny center", "", ""));
            bar.setOpaque(false);
            for (JComponent a : actions) bar.add(a);
            p.add(bar, "cell 2 0, align right");
        }
        return p;
    }

    /** 工具条：左对齐的筛选控件与按钮。 */
    static JPanel toolbar(JComponent... cs) {
        JPanel p = new JPanel(new MigLayout("insets " + S2 + " " + S2 + ", gap " + S2 + ", fillx, wrap",
                "[][grow,fill][][][][grow,fill][][][][grow,fill][][]", ""));
        p.setOpaque(false);
        for (JComponent c : cs) p.add(c);
        return p;
    }

    static JLabel fieldLabel(String text) {
        JLabel l = label(text, 13f, Font.PLAIN, MUTED);
        l.setBorder(new EmptyBorder(0, 0, 0, S1));
        return l;
    }

    /** 课程下拉框的用户可读文本，避免暴露 record 的内部字段。 */
    static void courseRenderer(javax.swing.JComboBox<?> combo) {
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                            boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof edu.peerreview.model.Course c) {
                    setText(c.code() + " · " + c.name());
                }
                return this;
            }
        });
    }

    /** 作业下拉框的用户可读文本，避免暴露 record 的内部字段。 */
    static void assignmentRenderer(javax.swing.JComboBox<?> combo) {
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                            boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof edu.peerreview.model.Assignment a) {
                    setText(a.title());
                }
                return this;
            }
        });
    }

    /** 白底卡片：标题（可选）+ 内容。 */
    static JPanel card(String title, JComponent content) {
        return new RoundedPanel(SURFACE, BORDER, RADIUS) {
            {
                setLayout(new BorderLayout());
                setBorder(new EmptyBorder(S4, S4, S4, S4));
                if (title != null) {
                    JPanel head = new JPanel(new BorderLayout());
                    head.setOpaque(false);
                    head.setBorder(new EmptyBorder(0, 0, S3, 0));
                    head.add(h2(title), BorderLayout.WEST);
                    add(head, BorderLayout.NORTH);
                }
                add(content, BorderLayout.CENTER);
            }
        };
    }

    static JPanel card(JComponent content) { return card(null, content); }

    /**
     * 页面主体：带统一页边距的内容区。主卡片占据剩余高度（CENTER），附加卡片依次放在下方（SOUTH，各自固定高度）。
     * 这样列表会撑满窗口，而不是缩成一条留出大片灰底。
     */
    static JPanel page(JComponent center, JComponent... below) {
        JPanel page = new JPanel(new BorderLayout());
        page.setOpaque(false);
        page.setBorder(new EmptyBorder(0, S6, S6, S6));
        page.add(center, BorderLayout.CENTER);
        if (below.length > 0) {
            JPanel south = new JPanel();
            south.setLayout(new javax.swing.BoxLayout(south, javax.swing.BoxLayout.Y_AXIS));
            south.setOpaque(false);
            for (JComponent c : below) {
                c.setAlignmentX(Component.LEFT_ALIGNMENT);
                south.add(javax.swing.Box.createVerticalStrut(S3));
                south.add(c);
            }
            page.add(south, BorderLayout.SOUTH);
        }
        return page;
    }

    static JScrollPane scroll(JComponent view) {
        JScrollPane sp = new JScrollPane(view);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        return sp;
    }

    // ---------- 状态标签 ----------
    static JComponent chip(String text) {
        Color fg, bg;
        switch (text) {
            case "待互评": fg = WARN; bg = WARN_SOFT; break;
            case "已完成互评": fg = SUCCESS; bg = SUCCESS_SOFT; break;
            case "盲评": fg = PURPLE; bg = PURPLE_SOFT; break;
            case "实名": case "学生": fg = MUTED; bg = hex("#F4F4F5"); break;
            case "教师": fg = ACCENT; bg = ACCENT_SOFT; break;
            default: fg = TEXT; bg = hex("#F4F4F5");
        }
        return chip(text, fg, bg);
    }

    static JComponent chip(String text, Color fg, Color bg) {
        JLabel l = label(text, 12f, Font.BOLD, fg);
        l.setOpaque(true);
        l.setBackground(bg);
        l.setHorizontalAlignment(SwingConstants.CENTER);
        l.setBorder(new EmptyBorder(3, 10, 3, 10));
        return l;
    }

    /** 表格单元格：把状态文本渲染为彩色标签。 */
    static final class ChipRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            String s = v == null ? "" : v.toString();
            if (sel) {
                setForeground(UIManager.getColor("Table.selectionForeground"));
                setBackground(UIManager.getColor("Table.selectionBackground"));
            } else {
                setForeground(t.getForeground());
                setBackground(t.getBackground());
            }
            JComponent chip = chip(s);
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            p.setBackground(sel ? UIManager.getColor("Table.selectionBackground") : t.getBackground());
            p.add(chip);
            return p;
        }
    }

    // ---------- 表格 ----------
    static void style(JTable table) {
        table.setRowHeight(40);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(ACCENT_SOFT);
        table.setSelectionForeground(TEXT);
        table.setGridColor(BORDER);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);
        table.setFont(font(14f, Font.PLAIN));
        JTableHeader h = table.getTableHeader();
        h.setFont(font(12.5f, Font.BOLD));
        h.setForeground(MUTED);
        h.setPreferredSize(new Dimension(0, 38));
        h.setReorderingAllowed(true);
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int i = 0; i < table.getColumnCount(); i++) {
            String name = table.getColumnName(i);
            if (name.equals("状态") || name.equals("盲评") || name.equals("角色")) table.getColumnModel().getColumn(i).setCellRenderer(new ChipRenderer());
            else if (name.contains("分") || name.contains("人数") || name.contains("权重")) table.getColumnModel().getColumn(i).setCellRenderer(right);
        }
    }

    /** 表格放在卡片里（标题可选）。 */
    static JPanel tableCard(String title, JTable table) {
        style(table);
        return card(title, scroll(table));
    }

    // ---------- 圆角面板 ----------
    static class RoundedPanel extends JPanel {
        private final Color fill;
        private final Color line;
        private final int radius;

        RoundedPanel(Color fill, Color line, int radius) {
            this.fill = fill;
            this.line = line;
            this.radius = radius;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill);
            g.fill(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, radius, radius));
            g.setColor(line);
            g.setStroke(new BasicStroke(1f));
            g.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, radius, radius));
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** 侧边导航项。 */
    static final class NavItem extends JButton {
        private boolean selected;

        NavItem(String icon, String text) {
            super(text, Icons.get(icon, MUTED));
            setFont(font(14f, Font.PLAIN));
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(S3);
            setFocusable(false);
            setOpaque(false);
            setBorder(new EmptyBorder(S2, S4, S2, S4));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setPreferredSize(new Dimension(Integer.MAX_VALUE, 40));
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            setRolloverEnabled(true);
        }

        void setActive(boolean sel) {
            this.selected = sel;
            setIcon(Icons.get(icon, sel ? ACCENT : MUTED));
            setForeground(sel ? ACCENT : TEXT);
            setFont(font(14f, sel ? Font.BOLD : Font.PLAIN));
            setBackground(sel ? ACCENT_SOFT : SURFACE);
            setOpaque(sel);
            repaint();
        }

        private String icon;

        NavItem icon(String name) { this.icon = name; return this; }
    }

    static NavItem nav(String icon, String text) {
        return new NavItem(icon, text).icon(icon);
    }

    /** 统计数字块（用于概览）。 */
    static JPanel metric(String value, String label) {
        return new RoundedPanel(SURFACE, BORDER, RADIUS) {
            {
                setLayout(new BorderLayout());
                setBorder(new EmptyBorder(S4, S4, S4, S4));
                add(Ui.label(value, 26f, Font.BOLD, TEXT), BorderLayout.CENTER);
                add(muted(label), BorderLayout.SOUTH);
                setPreferredSize(new Dimension(160, 96));
            }
        };
    }

    /** 圆形头像（首字），用于侧边栏用户卡片。 */
    static JComponent avatar(String initial, Color bg) {
        return new JPanel() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(bg);
                int d = Math.min(getWidth(), getHeight()) - 2;
                g.fillOval((getWidth() - d) / 2, (getHeight() - d) / 2, d, d);
                g.setColor(Color.WHITE);
                g.setFont(font(15f, Font.BOLD));
                java.awt.font.FontRenderContext frc = g.getFontRenderContext();
                java.awt.geom.Rectangle2D b = g.getFont().getStringBounds(initial, frc);
                g.drawString(initial, (int) ((getWidth() - b.getWidth()) / 2 - b.getX()),
                        (int) ((getHeight() - b.getHeight()) / 2 - b.getY()));
                g.dispose();
            }
        };
    }

    static List<JComponent> empty() { return List.of(); }
}
