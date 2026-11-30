package edu.peerreview.gui;

import edu.peerreview.model.Assignment;
import edu.peerreview.model.Course;
import edu.peerreview.model.ReviewRecord;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.service.AllocationService;
import edu.peerreview.util.ValidationUtil;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

/** 教师端：触发随机分配、补充分配、任务监控（表驱动过滤）、查看互评记录。 */
final class AllocationPanel extends AbstractPanel {

    private final JComboBox<Assignment> assignmentBox = new JComboBox<>();
    private final JComboBox<String> quickFilter = new JComboBox<>(new String[]{"全部任务", "status=PENDING", "status=COMPLETED"});
    private final JTextField extraFilter = new JTextField(16);
    private final DefaultTableModel taskModel = GuiUtil.tableModel("任务", "作业", "提交", "评审人", "盲评", "状态", "分配时间");
    private final JTable taskTable = new JTable(taskModel);
    private final DefaultTableModel recordModel = GuiUtil.tableModel("提交", "评审人", "总分", "评语", "时间");
    private final JTable recordTable = new JTable(recordModel);
    private final javax.swing.JEditorPane result = new javax.swing.JEditorPane();
    private final JPanel resultCard;

    AllocationPanel(MainFrame frame) {
        super(frame);
        JButton allocate = Ui.primary("随机分配 / 补充分配", Icons.get("shuffle", java.awt.Color.WHITE));
        JButton reallocate = Ui.button("清除待评并重新分配", Icons.get("refresh", Ui.MUTED));
        header("互评分配与监控", "每份作业随机分配 N 名学生评审（排除作者、不重复、优先任务少的学生）。可反复点击补齐。", reallocate, allocate);

        assignmentBox.setPreferredSize(new Dimension(260, 36));
        Ui.assignmentRenderer(assignmentBox);
        quickFilter.setPreferredSize(new Dimension(140, 36));
        extraFilter.setPreferredSize(new Dimension(190, 36));
        extraFilter.putClientProperty("JComponent.placeholderText", "附加条件，如 reviewer=3");
        JButton apply = Ui.button("应用过滤", Icons.get("search", Ui.MUTED));
        JPanel bar = Ui.toolbar(Ui.fieldLabel("作业"), assignmentBox, Ui.fieldLabel("过滤"), quickFilter, extraFilter, apply);
        bar.setBorder(new javax.swing.border.EmptyBorder(Ui.S1, Ui.S6, Ui.S2, Ui.S6));

        result.setContentType("text/html");
        result.setEditable(false);
        result.setOpaque(false);
        result.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        resultCard = Ui.card("分配结果", Ui.scroll(result));
        resultCard.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                resultCard.getBorder(), javax.swing.BorderFactory.createEmptyBorder(Ui.S3, Ui.S6, 0, Ui.S6)));
        resultCard.setVisible(false);

        JPanel north = new JPanel();
        north.setLayout(new javax.swing.BoxLayout(north, javax.swing.BoxLayout.Y_AXIS));
        north.setOpaque(false);
        bar.setAlignmentX(Component.LEFT_ALIGNMENT);
        resultCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        north.add(bar);
        north.add(resultCard);
        add(north, BorderLayout.NORTH);

        JPanel tasksCard = Ui.card("互评任务", Ui.scroll(taskTable));
        JPanel recordsCard = Ui.card("互评记录", Ui.scroll(recordTable));
        recordsCard.setPreferredSize(new Dimension(0, 280));

        add(Ui.page(tasksCard, recordsCard), BorderLayout.CENTER);
        Ui.style(taskTable);
        Ui.style(recordTable);

        assignmentBox.addActionListener(e -> GuiUtil.safe(this, this::reload));
        apply.addActionListener(e -> GuiUtil.safe(this, this::reload));
        quickFilter.addActionListener(e -> GuiUtil.safe(this, this::reload));
        allocate.addActionListener(e -> GuiUtil.safe(this, () -> allocate(false)));
        reallocate.addActionListener(e -> GuiUtil.safe(this, () -> allocate(true)));
        refresh();
    }

    private void allocate(boolean reallocate) {
        Assignment a = (Assignment) assignmentBox.getSelectedItem();
        if (a == null) {
            GuiUtil.showInfo(this, "请先选择作业");
            return;
        }
        if (reallocate && !GuiUtil.confirm(this, "将删除该作业所有“待互评”任务并重新随机分配（已完成任务保留），继续？")) return;
        AllocationService.AllocationResult r = reallocate
                ? frame.services().allocation.reallocate(frame.user(), a.id())
                : frame.services().allocation.allocate(frame.user(), a.id());
        StringBuilder sb = new StringBuilder("<html><body style='font-family:" + Ui.base().getFamily() + ";font-size:13px'>");
        sb.append("<b>每份作业需要 ").append(r.reviewsPerSubmission()).append(" 名评审，本次新增任务 ")
          .append("<span style='color:#2563EB'><b>").append(r.created()).append("</b></span> 条。</b><br/>");
        r.coverage().forEach((sub, n) -> sb.append("提交 #").append(sub).append("：").append(n).append(" 名评审　"));
        if (r.hasWarnings()) {
            sb.append("<br/><span style='color:#B45309'><b>提示：</b></span><br/>");
            r.warnings().forEach(w -> sb.append("<span style='color:#B45309'>• ").append(w).append("</span><br/>"));
        }
        sb.append("</body></html>");
        result.setText(sb.toString());
        resultCard.setVisible(true);
        reload();
    }

    private void reload() {
        Assignment a = (Assignment) assignmentBox.getSelectedItem();
        List<Object[]> tasks = new ArrayList<>();
        List<Object[]> records = new ArrayList<>();
        if (a != null) {
            List<String> specs = new ArrayList<>();
            String q = (String) quickFilter.getSelectedItem();
            if (q != null && q.contains("=")) specs.add(q);
            String extra = extraFilter.getText().trim();
            if (!extra.isEmpty()) specs.add(extra);
            for (ReviewTask t : frame.services().reviews.tasksForAssignment(frame.user(), a.id(), specs)) {
                tasks.add(new Object[]{t.id(), t.assignmentTitle(), "提交 #" + t.submissionId(), t.reviewerName(),
                        t.blindReview() ? "盲评" : "实名", t.status().label(), ValidationUtil.formatDateTime(t.createdAt())});
            }
            for (ReviewRecord r : frame.services().reviews.recordsForAssignment(frame.user(), a.id())) {
                String c = r.comment().replaceAll("\\s+", " ");
                records.add(new Object[]{"提交 #" + r.submissionId(), r.reviewerName(),
                        String.format("%.2f", r.totalScore()), c.length() > 120 ? c.substring(0, 120) + "…" : c,
                        ValidationUtil.formatDateTime(r.createdAt())});
            }
        }
        GuiUtil.fill(taskModel, tasks);
        GuiUtil.fill(recordModel, records);
    }

    @Override
    void refresh() {
        Integer keep = assignmentBox.getSelectedItem() == null ? null : ((Assignment) assignmentBox.getSelectedItem()).id();
        Vector<Assignment> v = new Vector<>();
        for (Course c : frame.services().courses.listForTeacher(frame.user())) {
            v.addAll(frame.services().assignments.listForCourse(frame.user(), c.id()));
        }
        assignmentBox.setModel(new javax.swing.DefaultComboBoxModel<>(v));
        if (keep != null) for (Assignment a : v) if (a.id() == keep) assignmentBox.setSelectedItem(a);
        reload();
    }
}
