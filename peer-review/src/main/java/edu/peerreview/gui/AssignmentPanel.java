package edu.peerreview.gui;

import edu.peerreview.model.Assignment;
import edu.peerreview.model.Course;
import edu.peerreview.model.RubricItem;
import edu.peerreview.util.ValidationUtil;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

/** 教师端：作业与评分细则管理（新增 / 编辑 / 删除 / 匿名互评开关）。 */
final class AssignmentPanel extends AbstractPanel {

    private final JComboBox<Course> courseBox = new JComboBox<>();
    private final DefaultTableModel model = GuiUtil.tableModel("作业名称", "盲评", "N / 份", "互评开启", "互评截止", "评分维度");
    private final JTable table = new JTable(model);
    private final javax.swing.JEditorPane detail = new javax.swing.JEditorPane();
    private final List<Assignment> current = new ArrayList<>();

    AssignmentPanel(MainFrame frame) {
        super(frame);
        JButton add = Ui.primary("新增作业", Icons.get("plus", java.awt.Color.WHITE));
        JButton edit = Ui.button("编辑", Icons.get("edit", Ui.MUTED));
        JButton toggle = Ui.button("开 / 关匿名互评", Icons.get("eye", Ui.MUTED));
        JButton delete = Ui.danger("删除", Icons.get("trash", Ui.DANGER));
        header("作业与评分细则", "为每份作业定义多维度的评分细则（权重 + 分值区间），设置每份作业的评审人数与互评时间窗。", delete, toggle, edit, add);

        courseBox.setPreferredSize(new java.awt.Dimension(280, 36));
        Ui.courseRenderer(courseBox);
        courseBox.addActionListener(e -> GuiUtil.safe(this, this::reloadTable));
        JPanel bar = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, Ui.S2, 0));
        bar.setOpaque(false);
        bar.setBorder(new javax.swing.border.EmptyBorder(0, Ui.S6, Ui.S3, Ui.S6));
        bar.add(Ui.fieldLabel("课程"));
        bar.add(courseBox);
        bar.add(Ui.muted("切换课程查看其作业；选中一行查看下方评分细则。"));
        add(bar, BorderLayout.NORTH);

        detail.setEditable(false);
        detail.setFont(Ui.font(14f, java.awt.Font.PLAIN));
        detail.setForeground(Ui.TEXT);
        detail.setOpaque(false);
        detail.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        JPanel detailCard = Ui.card("评分细则", Ui.scroll(detail));
        detailCard.setPreferredSize(new java.awt.Dimension(0, 190));

        add(Ui.page(Ui.card("作业列表", Ui.scroll(table)), detailCard), BorderLayout.CENTER);
        Ui.style(table);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showDetail();
        });
        add.addActionListener(e -> GuiUtil.safe(this, () -> edit(null)));
        edit.addActionListener(e -> GuiUtil.safe(this, () -> { Assignment a = selected(); if (a != null) edit(a); }));
        delete.addActionListener(e -> GuiUtil.safe(this, () -> {
            Assignment a = selected();
            if (a != null && GuiUtil.confirm(this, "删除作业“" + a.title() + "”？")) {
                frame.services().assignments.delete(frame.user(), a.id());
                reloadTable();
            }
        }));
        toggle.addActionListener(e -> GuiUtil.safe(this, () -> {
            Assignment a = selected();
            if (a == null) return;
            frame.services().assignments.setBlindReview(frame.user(), a.id(), !a.blindReview());
            reloadTable();
            GuiUtil.showInfo(this, "已" + (a.blindReview() ? "关闭" : "开启") + "匿名互评");
        }));
        refresh();
        if ("assignment".equals(System.getProperty("pr.demo.dialog"))) javax.swing.SwingUtilities.invokeLater(() -> edit(null));
    }

    private void edit(Assignment existing) {
        Course c = (Course) courseBox.getSelectedItem();
        if (c == null) {
            GuiUtil.showInfo(this, "请先创建并选择课程");
            return;
        }
        Assignment a = AssignmentDialog.show(this, c, existing);
        if (a == null) return;
        if (a.attachmentPath() != null && (existing == null || !a.attachmentPath().equals(existing.attachmentPath()))) {
            a = new Assignment(a.id(), a.courseId(), a.courseName(), a.title(), a.description(), a.blindReview(),
                    a.reviewsPerSubmission(), a.reviewOpenTime(), a.reviewDeadline(),
                    edu.peerreview.util.FileUtil.storeAttachment(java.nio.file.Path.of(a.attachmentPath()),
                            java.nio.file.Path.of(edu.peerreview.config.AppConfig.getInstance().get("attachment.dir", "data/attachments"))),
                    null, a.rubricItems());
        }
        frame.services().assignments.save(frame.user(), a);
        reloadTable();
    }

    private Assignment selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            GuiUtil.showInfo(this, "请先选择作业");
            return null;
        }
        return current.get(table.convertRowIndexToModel(row));
    }

    private void showDetail() {
        int row = table.getSelectedRow();
        if (row < 0) {
            detail.setText("选中一条作业查看评分细则。");
            return;
        }
        Assignment a = current.get(table.convertRowIndexToModel(row));
        StringBuilder sb = new StringBuilder();
        sb.append("<html><body style='font-family:")
          .append(Ui.base().getFamily()).append(";font-size:13px;color:#18181B'>");
        sb.append("<b>").append(esc(a.title())).append("</b><br/>");
        sb.append("<span style='color:#71717A'>").append(esc(a.description() == null ? "" : a.description())).append("</span><br/><br/>");
        sb.append("<table cellspacing=0 cellpadding=3>");
        int i = 1;
        for (RubricItem r : a.rubricItems()) {
            sb.append("<tr><td><b>").append(i++).append(". ").append(esc(r.name())).append("</b></td>")
              .append("<td style='color:#71717A'>权重 ").append(trim(r.weight())).append("%</td>")
              .append("<td style='color:#71717A'>").append(trim(r.minScore())).append(" ~ ").append(trim(r.maxScore())).append(" 分</td>")
              .append("<td style='color:#71717A'>").append(esc(r.description() == null ? "" : r.description())).append("</td></tr>");
        }
        sb.append("</table><br/><span style='color:#71717A'>附件：").append(a.attachmentPath() == null ? "无" : esc(a.attachmentPath())).append("</span>");
        sb.append("</body></html>");
        detail.setContentType("text/html");
        detail.setText(sb.toString());
    }

    private static String trim(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d); }
    private static String esc(String s) { return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    private void reloadTable() {
        Course c = (Course) courseBox.getSelectedItem();
        current.clear();
        List<Object[]> rows = new ArrayList<>();
        if (c != null) {
            for (Assignment a : frame.services().assignments.listForCourse(frame.user(), c.id())) {
                current.add(a);
                rows.add(new Object[]{a.title(), a.blindReview() ? "盲评" : "实名", a.reviewsPerSubmission(),
                        ValidationUtil.formatDateTime(a.reviewOpenTime()), ValidationUtil.formatDateTime(a.reviewDeadline()),
                        a.rubricItems().size()});
            }
        }
        GuiUtil.fill(model, rows);
        if (!current.isEmpty()) table.setRowSelectionInterval(0, 0);
        showDetail();
    }

    @Override
    void refresh() {
        Integer keep = courseBox.getSelectedItem() == null ? null : ((Course) courseBox.getSelectedItem()).id();
        Vector<Course> v = new Vector<>(frame.services().courses.listForTeacher(frame.user()));
        courseBox.setModel(new javax.swing.DefaultComboBoxModel<>(v));
        if (keep != null) for (Course c : v) if (c.id() == keep) courseBox.setSelectedItem(c);
        reloadTable();
    }
}
