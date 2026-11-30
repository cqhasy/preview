package edu.peerreview.gui;

import edu.peerreview.model.Assignment;
import edu.peerreview.model.Course;
import edu.peerreview.model.ReviewRecord;
import edu.peerreview.model.RubricItem;
import edu.peerreview.model.Submission;
import edu.peerreview.service.SearchService;
import edu.peerreview.util.ValidationUtil;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

/** 教师端：查看全部提交 + 正则搜索 + 查看某份提交的互评记录。 */
final class SubmissionPanel extends AbstractPanel {

    private static final Assignment ALL = new Assignment(-1, -1, "", "全部作业", "", false, 0, null, null, null, null, List.of());

    private final JComboBox<Course> courseBox = new JComboBox<>();
    private final JComboBox<Assignment> assignmentBox = new JComboBox<>();
    private final JTextField regex = new JTextField(22);
    private final DefaultTableModel model = GuiUtil.tableModel("作业", "提交人", "提交时间", "内容摘要", "附件");
    private final JTable table = new JTable(model);
    private final JTextArea preview = new JTextArea();
    private final List<Submission> current = new ArrayList<>();

    SubmissionPanel(MainFrame frame) {
        super(frame);
        JButton reviews = Ui.button("查看互评记录", Icons.get("list", Ui.MUTED));
        JButton delete = Ui.danger("删除提交", Icons.get("trash", Ui.DANGER));
        JButton open = Ui.button("打开附件", Icons.get("link", Ui.MUTED));
        header("提交与搜索", "按课程 / 作业筛选全部提交，或用正则表达式搜索作业内容（例如 策略模式、设计|测试）。", open, reviews, delete);

        courseBox.setPreferredSize(new Dimension(190, 36));
        assignmentBox.setPreferredSize(new Dimension(220, 36));
        Ui.courseRenderer(courseBox);
        Ui.assignmentRenderer(assignmentBox);
        regex.setPreferredSize(new Dimension(220, 36));
        regex.putClientProperty("JComponent.placeholderText", "正则表达式，留空显示全部");
        JButton search = Ui.primary("搜索", Icons.get("search", java.awt.Color.WHITE));
        JButton clear = Ui.button("清除条件", null);
        JPanel bar = Ui.toolbar(Ui.fieldLabel("课程"), courseBox, Ui.fieldLabel("作业"), assignmentBox, Ui.fieldLabel("正则"), regex, search, clear);
        bar.setBorder(new javax.swing.border.EmptyBorder(Ui.S1, Ui.S6, Ui.S2, Ui.S6));
        add(bar, BorderLayout.NORTH);

        preview.setEditable(false);
        preview.setLineWrap(true);
        preview.setFont(Ui.font(14f, java.awt.Font.PLAIN));
        preview.setForeground(Ui.TEXT);
        preview.setOpaque(false);
        preview.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        JPanel previewCard = Ui.card("内容预览", Ui.scroll(preview));
        previewCard.setPreferredSize(new Dimension(0, 200));

        add(Ui.page(Ui.card("提交列表", Ui.scroll(table)), previewCard), BorderLayout.CENTER);
        Ui.style(table);

        courseBox.addActionListener(e -> GuiUtil.safe(this, () -> { loadAssignments(); reload(); }));
        assignmentBox.addActionListener(e -> GuiUtil.safe(this, this::reload));
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) showPreview(); });
        search.addActionListener(e -> GuiUtil.safe(this, this::reload));
        regex.addActionListener(e -> GuiUtil.safe(this, this::reload));
        clear.addActionListener(e -> GuiUtil.safe(this, () -> { regex.setText(""); reload(); }));
        reviews.addActionListener(e -> GuiUtil.safe(this, this::showReviews));
        delete.addActionListener(e -> GuiUtil.safe(this, () -> {
            Submission s = selected();
            if (s != null && GuiUtil.confirm(this, "删除该提交及其互评记录？")) {
                frame.services().submissions.delete(frame.user(), s.id());
                reload();
            }
        }));
        open.addActionListener(e -> GuiUtil.safe(this, this::openAttachment));
        refresh();
    }

    private void showReviews() {
        Submission s = selected();
        if (s == null) return;
        var svc = frame.services();
        Assignment a = svc.assignments.get(s.assignmentId());
        List<ReviewRecord> rs = svc.reviews.recordsForAssignment(frame.user(), s.assignmentId()).stream()
                .filter(r -> r.submissionId() == s.id()).toList();
        StringBuilder sb = new StringBuilder("<html><body style='font-family:" + Ui.base().getFamily() + ";font-size:13px'>");
        sb.append("<b>").append(esc(a.title())).append("</b><br/><span style='color:#71717A'>提交人：").append(esc(s.studentName()))
          .append("　互评人数：").append(rs.size()).append("</span><br/><br/>");
        if (rs.isEmpty()) sb.append("尚无互评记录。");
        int i = 1;
        for (ReviewRecord r : rs) {
            sb.append("<b>评审 ").append(i++).append("</b>　").append(esc(r.reviewerName())).append("　")
              .append("<span style='color:#2563EB'><b>").append(String.format("%.2f", r.totalScore())).append("</b></span> 分　")
              .append("<span style='color:#71717A'>").append(ValidationUtil.formatDateTime(r.createdAt())).append("</span><br/>");
            for (RubricItem item : a.rubricItems()) {
                Double sc = r.scoresByRubricItemId().get(item.id());
                sb.append("&nbsp;&nbsp;").append(esc(item.name())).append("：").append(sc == null ? "-" : String.format("%.0f", sc)).append("　");
            }
            sb.append("<br/><span style='color:#71717A'>评语：</span>").append(esc(r.comment())).append("<br/><br/>");
        }
        sb.append("</body></html>");
        javax.swing.JEditorPane pane = new javax.swing.JEditorPane("text/html", sb.toString());
        pane.setEditable(false);
        pane.setBackground(Ui.SURFACE);
        javax.swing.JScrollPane sp = Ui.scroll(pane);
        sp.setPreferredSize(new Dimension(680, 480));
        javax.swing.JOptionPane.showMessageDialog(this, sp, "互评记录", javax.swing.JOptionPane.INFORMATION_MESSAGE);
    }

    private static String esc(String s) { return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    private Submission selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            GuiUtil.showInfo(this, "请先选择一条提交");
            return null;
        }
        return current.get(table.convertRowIndexToModel(row));
    }

    private void showPreview() {
        int row = table.getSelectedRow();
        preview.setText(row < 0 ? "选中一条提交查看内容。" : current.get(table.convertRowIndexToModel(row)).content());
    }

    private void openAttachment() {
        Submission s = selected();
        if (s == null || s.attachmentPath() == null) {
            GuiUtil.showInfo(this, "该提交没有附件");
            return;
        }
        try {
            java.awt.Desktop.getDesktop().open(java.nio.file.Path.of(s.attachmentPath()).toFile());
        } catch (Exception ex) {
            GuiUtil.showError(this, "无法打开附件：" + ex.getMessage());
        }
    }

    private void loadAssignments() {
        Vector<Assignment> v = new Vector<>();
        v.add(ALL);
        Course c = (Course) courseBox.getSelectedItem();
        if (c != null) v.addAll(frame.services().assignments.listForCourse(frame.user(), c.id()));
        assignmentBox.setModel(new javax.swing.DefaultComboBoxModel<>(v));
    }

    private void reload() {
        Course c = (Course) courseBox.getSelectedItem();
        Assignment a = (Assignment) assignmentBox.getSelectedItem();
        current.clear();
        if (c == null) {
            GuiUtil.fill(model, List.of());
            return;
        }
        SearchService.Scope scope = new SearchService.Scope(c.id(), a == null || a.id() < 0 ? null : a.id());
        String pattern = regex.getText().trim();
        List<Submission> list = pattern.isEmpty()
                ? (scope.assignmentId() == null ? frame.services().submissions.listForCourse(frame.user(), c.id())
                                                   : frame.services().submissions.listForAssignment(frame.user(), scope.assignmentId()))
                : frame.services().search.searchSubmissions(frame.user(), pattern, scope);
        current.addAll(list);
        List<Object[]> rows = new ArrayList<>();
        for (Submission s : list) {
            String summary = s.content().replaceAll("\\s+", " ");
            rows.add(new Object[]{s.assignmentTitle(), s.studentName(), ValidationUtil.formatDateTime(s.submittedAt()),
                    summary.length() > 90 ? summary.substring(0, 90) + "…" : summary,
                    s.attachmentPath() == null ? "" : java.nio.file.Path.of(s.attachmentPath()).getFileName().toString()});
        }
        GuiUtil.fill(model, rows);
        showPreview();
    }

    @Override
    void refresh() {
        Vector<Course> v = new Vector<>(frame.services().courses.listForTeacher(frame.user()));
        courseBox.setModel(new javax.swing.DefaultComboBoxModel<>(v));
        loadAssignments();
        reload();
    }
}
