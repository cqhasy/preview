package edu.peerreview.gui;

import edu.peerreview.model.Assignment;
import edu.peerreview.model.RubricItem;
import edu.peerreview.model.Submission;
import edu.peerreview.util.ValidationUtil;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.miginfocom.swing.MigLayout;

/** 学生端：查看作业要求、提交 / 更新作业文本（可附文档）。 */
final class MySubmissionPanel extends AbstractPanel {

    private final JComboBox<Assignment> assignmentBox = new JComboBox<>();
    private final javax.swing.JEditorPane requirement = new javax.swing.JEditorPane();
    private final JTextArea content = new JTextArea();
    private final JLabel attachmentLabel = Ui.muted("未选择附件");
    private final JButton submit = Ui.primary("提交作业", Icons.get("send", java.awt.Color.WHITE));
    private final DefaultTableModel model = GuiUtil.tableModel("作业", "提交时间", "附件", "内容摘要");
    private final JTable table = new JTable(model);
    private final List<Submission> current = new ArrayList<>();
    private Path pendingAttachment;

    MySubmissionPanel(MainFrame frame) {
        super(frame);
        assignmentBox.setPreferredSize(new Dimension(300, 36));
        Ui.assignmentRenderer(assignmentBox);
        JButton refresh = Ui.button("刷新", Icons.get("refresh", Ui.MUTED));
        header("我的提交", "选择作业查看要求与评分细则，填写作业文本后提交；已提交的作业可以继续更新直到互评开始。", refresh);
        JPanel bar = Ui.toolbar(Ui.fieldLabel("作业"), assignmentBox);
        bar.setBorder(new javax.swing.border.EmptyBorder(Ui.S1, Ui.S6, Ui.S2, Ui.S6));
        add(bar, BorderLayout.NORTH);

        // 左：要求 + 编辑区
        requirement.setContentType("text/html");
        requirement.setEditable(false);
        requirement.setOpaque(false);
        requirement.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        JPanel reqCard = Ui.card("作业要求与评分细则", Ui.scroll(requirement));
        reqCard.setPreferredSize(new Dimension(0, 260));

        content.setLineWrap(true);
        content.setFont(Ui.font(14f, java.awt.Font.PLAIN));
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(Ui.S2, Ui.S2, Ui.S2, Ui.S2));
        JButton choose = Ui.button("选择附件（可选）", Icons.get("link", Ui.MUTED));
        choose.addActionListener(e -> chooseAttachment());
        submit.addActionListener(e -> GuiUtil.safe(this, this::submit));
        JPanel formBar = new JPanel(new MigLayout("insets 0, gap " + Ui.S2, "[grow,fill][]", ""));
        formBar.setOpaque(false);
        formBar.setBorder(new javax.swing.border.EmptyBorder(Ui.S3, 0, 0, 0));
        formBar.add(choose);
        formBar.add(attachmentLabel, "growx");
        JPanel formFooter = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][]", ""));
        formFooter.setOpaque(false);
        formFooter.add(formBar, "cell 0 0, growx");
        formFooter.add(submit, "cell 1 0, align right");
        JPanel editor = new JPanel(new BorderLayout());
        editor.setOpaque(false);
        editor.add(Ui.scroll(content), BorderLayout.CENTER);
        editor.add(formFooter, BorderLayout.SOUTH);
        JPanel editCard = Ui.card("作业文本（必填）", editor);

        JPanel left = new JPanel(new MigLayout("insets 0, fill, wrap 1, gapy " + Ui.S3,
                "[grow,fill]", "[shrink 0][grow,fill]"));
        left.setOpaque(false);
        left.add(reqCard, "growx");
        left.add(editCard, "grow");

        // 右：我的提交记录
        JPanel rightCard = Ui.card("我的提交记录", Ui.scroll(table));
        javax.swing.JSplitPane split = new javax.swing.JSplitPane(javax.swing.JSplitPane.HORIZONTAL_SPLIT, left, rightCard);
        split.setResizeWeight(0.68);
        split.setDividerLocation(0.68);
        split.setOpaque(false);
        split.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        split.setBorder(null);
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(new javax.swing.border.EmptyBorder(0, Ui.S6, Ui.S6, Ui.S6));
        body.add(split, BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);
        Ui.style(table);

        assignmentBox.addActionListener(e -> GuiUtil.safe(this, () -> { showRequirement(); loadMine(); }));
        refresh.addActionListener(e -> GuiUtil.safe(this, this::refresh));
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) loadSelected(); });
        refresh();
    }

    private void chooseAttachment() {
        javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
        if (fc.showOpenDialog(this) == javax.swing.JFileChooser.APPROVE_OPTION) {
            pendingAttachment = fc.getSelectedFile().toPath();
            attachmentLabel.setText(pendingAttachment.getFileName().toString());
            attachmentLabel.setForeground(Ui.ACCENT);
        }
    }

    private void submit() {
        Assignment a = (Assignment) assignmentBox.getSelectedItem();
        if (a == null) return;
        var svc = frame.services();
        Submission existing = svc.submissions.findMine(a.id(), frame.user().id()).orElse(null);
        if (existing != null) {
            svc.submissions.update(frame.user(), existing.id(), content.getText(), pendingAttachment);
            GuiUtil.showInfo(this, "已更新提交");
        } else {
            svc.submissions.submit(frame.user(), a.id(), content.getText(), pendingAttachment);
            GuiUtil.showInfo(this, "提交成功");
        }
        pendingAttachment = null;
        attachmentLabel.setText("未选择附件");
        attachmentLabel.setForeground(Ui.MUTED);
        loadMine();
    }

    private void showRequirement() {
        Assignment a = (Assignment) assignmentBox.getSelectedItem();
        if (a == null) {
            requirement.setText("<html><body style='font-family:" + Ui.base().getFamily() + ";color:#71717A'>暂无可提交的作业。</body></html>");
            return;
        }
        StringBuilder sb = new StringBuilder("<html><body style='font-family:" + Ui.base().getFamily() + ";font-size:13px'>");
        sb.append("<div style='font-size:16px'><b>").append(esc(a.title())).append("</b></div>");
        sb.append("<div style='color:#71717A'>").append(esc(a.courseName())).append("</div><br/>");
        sb.append(esc(a.description() == null ? "" : a.description()).replace("\n", "<br/>")).append("<br/><br/>");
        sb.append("<b>评分细则</b><br/>");
        for (RubricItem r : a.rubricItems()) {
            sb.append("<b>").append(r.seq()).append(". ").append(esc(r.name())).append("</b>")
              .append("<span style='color:#71717A'>　权重 ").append(trim(r.weight())).append("%　").append(trim(r.minScore())).append(" ~ ").append(trim(r.maxScore())).append(" 分</span>");
            if (r.description() != null && !r.description().isBlank()) sb.append("<br/><span style='color:#71717A'>").append(esc(r.description())).append("</span>");
            sb.append("<br/>");
        }
        sb.append("<br/><span style='color:#71717A'>互评方式：").append(a.blindReview() ? "盲评" : "实名").append("　每份 ").append(a.reviewsPerSubmission())
          .append(" 名评审　互评时间 ").append(ValidationUtil.formatDateTime(a.reviewOpenTime())).append(" ~ ").append(ValidationUtil.formatDateTime(a.reviewDeadline())).append("</span>");
        if (a.attachmentPath() != null) {
            sb.append("<br/><span style='color:#71717A'>教师附件：").append(esc(Path.of(a.attachmentPath()).getFileName().toString())).append("</span>");
        }
        sb.append("</body></html>");
        requirement.setText(sb.toString());
        requirement.setCaretPosition(0);
    }

    private static String trim(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d); }
    private static String esc(String s) { return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    private void loadMine() {
        Assignment a = (Assignment) assignmentBox.getSelectedItem();
        current.clear();
        List<Object[]> rows = new ArrayList<>();
        if (a != null) {
            for (Submission s : frame.services().submissions.listForStudent(frame.user().id())) {
                if (s.assignmentId() != a.id()) continue;
                current.add(s);
                String summary = s.content().replaceAll("\\s+", " ");
                rows.add(new Object[]{s.assignmentTitle(), ValidationUtil.formatDateTime(s.submittedAt()),
                        s.attachmentPath() == null ? "" : Path.of(s.attachmentPath()).getFileName().toString(),
                        summary.length() > 80 ? summary.substring(0, 80) + "…" : summary});
            }
        }
        GuiUtil.fill(model, rows);
        if (current.isEmpty()) {
            submit.setText("提交作业");
        } else {
            table.setRowSelectionInterval(0, 0);
        }
    }

    private void loadSelected() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Submission s = current.get(table.convertRowIndexToModel(row));
        content.setText(s.content());
        submit.setText("更新提交");
    }

    @Override
    void refresh() {
        List<Assignment> all = frame.services().assignments.listForStudent(frame.user().id());
        assignmentBox.setModel(new javax.swing.DefaultComboBoxModel<>(new java.util.Vector<>(all)));
        showRequirement();
        loadMine();
    }
}
