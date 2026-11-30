package edu.peerreview.gui;

import edu.peerreview.model.Assignment;
import edu.peerreview.model.Course;
import edu.peerreview.model.RubricItem;
import edu.peerreview.service.StatsService;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

/** 教师端：成绩统计（平均 / 最高 / 最低 + 各维度平均）与 CSV 导出。 */
final class StatsPanel extends AbstractPanel {

    private final JComboBox<Assignment> assignmentBox = new JComboBox<>();
    private final JTable table = new JTable();
    private final JPanel tableHolder = new JPanel(new java.awt.BorderLayout());
    private final javax.swing.JEditorPane summary = new javax.swing.JEditorPane();

    StatsPanel(MainFrame frame) {
        super(frame);
        JButton export = Ui.primary("导出 CSV", Icons.get("download", java.awt.Color.WHITE));
        assignmentBox.setPreferredSize(new Dimension(280, 36));
        Ui.assignmentRenderer(assignmentBox);
        assignmentBox.addActionListener(e -> GuiUtil.safe(this, this::reload));
        header("统计与导出", "每份作业的综合互评分数由加权规则自动计算；这里汇总平均 / 最高 / 最低分，并可导出 CSV 直接粘贴到成绩表。",
                assignmentBox, export);

        JPanel spacer = new JPanel();
        spacer.setOpaque(false);
        spacer.setPreferredSize(new Dimension(0, Ui.S2));
        add(spacer, BorderLayout.NORTH);

        summary.setContentType("text/html");
        summary.setEditable(false);
        summary.setOpaque(false);
        summary.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        JPanel summaryCard = Ui.card("汇总", Ui.scroll(summary));
        summaryCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        summaryCard.setPreferredSize(new Dimension(0, 150));

        tableHolder.setOpaque(false);
        javax.swing.JScrollPane tableScroll = new javax.swing.JScrollPane(table);
        tableScroll.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        JPanel tableCard = Ui.card("学生成绩", tableScroll);
        tableCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        add(Ui.page(tableCard, summaryCard), BorderLayout.CENTER);

        export.addActionListener(e -> GuiUtil.safe(this, this::export));
        refresh();
    }

    private void reload() {
        Assignment a = (Assignment) assignmentBox.getSelectedItem();
        if (a == null) return;
        List<StatsService.SubmissionStats> stats = frame.services().stats.summarize(frame.user(), a.id());

        List<String> cols = new ArrayList<>(List.of("学生", "评审人数", "平均分", "最高分", "最低分"));
        for (RubricItem r : a.rubricItems()) cols.add(r.name());
        DefaultTableModel m = GuiUtil.tableModel(cols.toArray(new String[0]));
        List<Object[]> rows = new ArrayList<>();
        for (StatsService.SubmissionStats s : stats) {
            List<Object> row = new ArrayList<>();
            row.add(s.submission().studentName());
            row.add(s.reviewerCount() == 0 ? "—" : s.reviewerCount());
            row.add(s.avg() == null ? "—" : String.format("%.2f", s.avg()));
            row.add(s.max() == null ? "—" : String.format("%.2f", s.max()));
            row.add(s.min() == null ? "—" : String.format("%.2f", s.min()));
            for (RubricItem r : a.rubricItems()) {
                Double v = s.avgByRubric().get(r.id());
                row.add(v == null ? "—" : String.format("%.1f", v));
            }
            rows.add(row.toArray());
        }
        table.setModel(m);
        GuiUtil.fill(m, rows);
        Ui.style(table);
        if (!rows.isEmpty()) table.setRowSelectionInterval(0, 0);

        long reviewed = stats.stream().filter(s -> s.reviewerCount() > 0).count();
        double overall = stats.stream().filter(s -> s.avg() != null).mapToDouble(StatsService.SubmissionStats::avg).average().orElse(Double.NaN);
        StringBuilder sb = new StringBuilder("<html><body style='font-family:" + Ui.base().getFamily() + ";font-size:13px'>");
        sb.append("<table cellspacing=0 cellpadding=8><tr>");
        sb.append(metric(stats.size(), "提交数")).append(metric(reviewed, "已有互评")).append(metric(stats.size() - reviewed, "待互评"))
          .append(metric(Double.isNaN(overall) ? "—" : String.format("%.2f", overall), "全班平均"));
        sb.append("</tr></table><br/><span style='color:#71717A'>未评作业的分数显示为“—”；评分维度列为该维度的跨评审平均分。</span>");
        sb.append("</body></html>");
        summary.setText(sb.toString());
    }

    private static String metric(Object value, Object label) {
        return "<td style='padding-right:40px'><div style='font-size:22px'><b>" + value + "</b></div><div style='color:#71717A;font-size:12px'>" + label + "</div></td>";
    }

    private void export() {
        Assignment a = (Assignment) assignmentBox.getSelectedItem();
        if (a == null) return;
        javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
        fc.setFileSelectionMode(javax.swing.JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("选择导出目录");
        if (fc.showSaveDialog(this) != javax.swing.JFileChooser.APPROVE_OPTION) return;
        java.nio.file.Path p = frame.services().stats.exportCsv(frame.user(), a.id(), fc.getSelectedFile().toPath());
        GuiUtil.showInfo(this, "已导出：\n" + p.toAbsolutePath());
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
