package edu.peerreview.gui;

import edu.peerreview.AiException;
import edu.peerreview.ValidationException;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.ReviewRecord;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.RubricItem;
import edu.peerreview.service.ReviewService;
import edu.peerreview.util.ValidationUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import net.miginfocom.swing.MigLayout;

/**
 * 打分评审窗口：左侧作业内容，右侧按“1 打分 → 2 看 AI 参考 → 3 写评语”三步组织。
 * 盲评模式下作者信息已由业务层屏蔽；AI 意见只读、不落库。
 */
final class ReviewDialog extends JDialog {

    private final MainFrame frame;
    private final ReviewService.ReviewWorkItem item;
    private final Map<Integer, JTextField> scoreInputs = new LinkedHashMap<>();
    private final JLabel totalLabel = Ui.label("—", 30f, Font.BOLD, Ui.TEXT);
    private final JEditorPane contentPane = new JEditorPane();
    private final JTextArea aiOut = new JTextArea();
    private final JTextArea comment = new JTextArea(5, 40);
    private final JButton aiButton = Ui.button("获取 AI 参考意见", Icons.get("star", Ui.ACCENT));
    private final JButton save = Ui.primary("提交人工互评", Icons.get("send", java.awt.Color.WHITE));

    ReviewDialog(MainFrame frame, int taskId) {
        super(frame, "互评评审", true);
        this.frame = frame;
        this.item = frame.services().reviews.open(frame.user(), taskId);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        setBackground(Ui.BG);
        add(header(), BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, submissionPanel(), scoringColumn());
        split.setResizeWeight(0.4);
        split.setDividerLocation(500);
        split.setMinimumSize(new Dimension(960, 0));
        split.setBorder(BorderFactory.createEmptyBorder(0, Ui.S6, Ui.S6, Ui.S6));
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        setSize(1320, 880);
        setLocationRelativeTo(frame);
        bind();
    }

    // ---------- 顶部：标题 + 状态 ----------
    private JComponent header() {
        Assignment a = item.assignment();
        ReviewTask t = item.task();
        JPanel p = new JPanel(new MigLayout("insets " + Ui.S4 + " " + Ui.S6 + ", fillx, wrap",
                "[grow,fill][][]", "[][][]"));
        p.setBackground(Ui.SURFACE);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(Ui.S4, Ui.S6, Ui.S4, Ui.S6)));
        p.add(Ui.h1(a.title()), "split 3, growx");
        p.add(Ui.chip(item.isBlind() ? "盲评" : "实名"));
        p.add(Ui.chip(t.status().label()), "wrap");
        p.add(Ui.muted("作者：" + item.authorLabel()
                + "　·　评审人：" + frame.user().displayName()
                + (item.isBlind() ? "　·　盲评已隐藏作者身份" : "")), "span 3, growx");
        p.add(Ui.muted("互评时间：" + ValidationUtil.formatDateTime(a.reviewOpenTime())
                + " ~ " + ValidationUtil.formatDateTime(a.reviewDeadline())), "span 3, growx");
        return p;
    }

    // ---------- 左侧：作业内容 ----------
    private JComponent submissionPanel() {
        contentPane.setContentType("text/html");
        contentPane.setEditable(false);
        contentPane.setBackground(Ui.SURFACE);
        contentPane.setBorder(BorderFactory.createEmptyBorder(Ui.S2, Ui.S2, Ui.S2, Ui.S2));
        contentPane.setText("<html><body style='font-family:" + Ui.base().getFamily() + ";font-size:14px;line-height:1.6'>"
                + esc(item.submission().content()).replace("\n", "<br/>") + "</body></html>");
        contentPane.setCaretPosition(0);
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(Ui.scroll(contentPane), BorderLayout.CENTER);
        if (item.submission().attachmentPath() != null) {
            JButton open = Ui.button("打开附件：" + java.nio.file.Path.of(item.submission().attachmentPath()).getFileName(), Icons.get("link", Ui.MUTED));
            open.addActionListener(e -> openAttachment(item.submission().attachmentPath()));
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            bar.setOpaque(false);
            bar.setBorder(BorderFactory.createEmptyBorder(Ui.S2, 0, 0, 0));
            bar.add(open);
            body.add(bar, BorderLayout.SOUTH);
        }
        return Ui.card("作业内容（只读）", body);
    }

    // ---------- 右侧：三步 ----------
    private JComponent scoringColumn() {
        JPanel col = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy " + Ui.S3,
                "[grow,fill]", ""));
        col.setOpaque(false);
        JPanel scoring = Ui.card("1　逐项打分（AI 不参与打分）", rubricGrid());
        JPanel ai = Ui.card("2　AI 辅助参考意见（只读，不会保存为互评结果）", aiPanel());
        JPanel cmt = Ui.card("3　人工评语（必填）", commentPanel());
        col.add(scoring, "growx");
        col.add(ai, "growx");
        col.add(cmt, "growx");
        JScrollPane sp = Ui.scroll(col);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        return sp;
    }

    private JComponent rubricGrid() {
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 0, 6, 0);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;
        for (RubricItem r : item.assignment().rubricItems()) {
            g.gridx = 0;
            g.gridy = y;
            g.weightx = 1;
            JPanel texts = new JPanel(new GridBagLayout());
            texts.setOpaque(false);
            GridBagConstraints t = new GridBagConstraints();
            t.gridx = 0;
            t.gridy = 0;
            t.anchor = GridBagConstraints.WEST;
            texts.add(Ui.label(r.seq() + ". " + r.name(), 14f, Font.BOLD, Ui.TEXT), t);
            t.gridy = 1;
            t.insets = new Insets(2, 0, 0, 0);
            texts.add(Ui.muted("权重 " + trim(r.weight()) + "%　分值区间 " + trim(r.minScore()) + " ~ " + trim(r.maxScore())
                    + (r.description() == null || r.description().isBlank() ? "" : "　" + r.description())), t);
            grid.add(texts, g);
            g.gridx = 1;
            g.weightx = 0;
            JTextField tf = new JTextField(6);
            tf.setFont(Ui.font(16f, Font.BOLD));
            tf.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
            tf.setPreferredSize(new Dimension(96, 38));
            tf.putClientProperty("JComponent.placeholderText", trim(r.minScore()) + "~" + trim(r.maxScore()));
            tf.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                public void insertUpdate(javax.swing.event.DocumentEvent e) { updateTotal(); }
                public void removeUpdate(javax.swing.event.DocumentEvent e) { updateTotal(); }
                public void changedUpdate(javax.swing.event.DocumentEvent e) { updateTotal(); }
            });
            scoreInputs.put(r.id(), tf);
            grid.add(tf, g);
            y++;
        }
        g.gridx = 0;
        g.gridy = y;
        g.gridwidth = 2;
        g.insets = new Insets(Ui.S3, 0, 0, 0);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER), BorderFactory.createEmptyBorder(Ui.S3, 0, 0, 0)));
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, Ui.S3, 0));
        left.setOpaque(false);
        left.add(Ui.muted("加权总分"));
        left.add(totalLabel);
        left.add(Ui.muted("策略：" + frame.services().scoringStrategy.name() + "　权重按比例折算为百分制"));
        footer.add(left, BorderLayout.WEST);
        grid.add(footer, g);
        return grid;
    }

    private JComponent aiPanel() {
        aiOut.setEditable(false);
        aiOut.setLineWrap(true);
        aiOut.setFont(Ui.font(14f, Font.PLAIN));
        aiOut.setText("点击右侧按钮，AI 将依据评分细则给出逐条参考意见。\n打分与评语仍需由你本人完成。");
        aiOut.setBorder(BorderFactory.createEmptyBorder());
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(0, 0, Ui.S2, 0));
        bar.add(aiButton);
        body.add(bar, BorderLayout.NORTH);
        JScrollPane sp = Ui.scroll(aiOut);
        sp.setPreferredSize(new Dimension(0, 170));
        body.add(sp, BorderLayout.CENTER);
        return body;
    }

    private JComponent commentPanel() {
        comment.setLineWrap(true);
        comment.setFont(Ui.font(14f, Font.PLAIN));
        comment.setBorder(BorderFactory.createEmptyBorder());
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        JScrollPane sp = Ui.scroll(comment);
        sp.setPreferredSize(new Dimension(0, 110));
        body.add(sp, BorderLayout.CENTER);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(Ui.S2, 0, 0, 0));
        bar.add(save);
        body.add(bar, BorderLayout.SOUTH);
        return body;
    }

    // ---------- 行为 ----------
    private void bind() {
        if (item.isCompleted()) {
            ReviewRecord r = item.existing();
            r.scoresByRubricItemId().forEach((id, sc) -> {
                JTextField tf = scoreInputs.get(id);
                if (tf != null) { tf.setText(trim(sc)); tf.setEditable(false); }
            });
            comment.setText(r.comment());
            comment.setEditable(false);
            save.setText("已完成互评（只读）");
            save.setEnabled(false);
            aiButton.setEnabled(false);
            aiOut.setText("该任务已完成互评。总分：" + String.format("%.2f", r.totalScore()));
            updateTotal();
            return;
        }
        aiButton.addActionListener(e -> GuiUtil.safe(this, this::callAi));
        save.addActionListener(e -> GuiUtil.safe(this, this::submit));
    }

    private void updateTotal() {
        try {
            double total = frame.services().scoringStrategy.compute(item.assignment().rubricItems(), readScores(false));
            totalLabel.setText(String.format("%.2f", total));
            totalLabel.setForeground(Ui.ACCENT);
        } catch (RuntimeException ex) {
            totalLabel.setText("—");
            totalLabel.setForeground(Ui.MUTED);
        }
    }

    private Map<Integer, Double> readScores(boolean strict) {
        Map<Integer, Double> out = new TreeMap<>();
        for (Map.Entry<Integer, JTextField> e : scoreInputs.entrySet()) {
            String t = e.getValue().getText().trim();
            if (t.isEmpty()) {
                throw new ValidationException(strict ? "尚有评分维度未打分，请完成全部维度后再提交" : "");
            }
            try {
                out.put(e.getKey(), Double.parseDouble(t));
            } catch (NumberFormatException nfe) {
                throw new ValidationException("得分必须是数字：" + t);
            }
        }
        return out;
    }

    private void callAi() {
        aiButton.setEnabled(false);
        aiOut.setText("正在请求 " + frame.ai().client().name() + " …");
        var submission = item.submission();
        var assignment = item.assignment();
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws AiException {
                return frame.ai().referenceOpinion(assignment, submission);
            }
            @Override protected void done() {
                aiButton.setEnabled(true);
                try {
                    aiOut.setText("【来源：" + frame.ai().client().name() + "】\n" + get());
                    aiOut.setCaretPosition(0);
                } catch (Exception ex) {
                    aiOut.setText("获取 AI 参考意见失败：" + ex.getMessage() + "\n你可以忽略 AI，直接人工打分。");
                }
            }
        }.execute();
    }

    private void submit() {
        Map<Integer, Double> scores = readScores(true);
        double total = frame.services().scoringStrategy.compute(item.assignment().rubricItems(), scores);
        String text = comment.getText();
        if (text == null || text.isBlank()) throw new ValidationException("请撰写人工评语");
        if (!GuiUtil.confirm(this, String.format("确认提交？加权总分 %.2f，提交后不可修改。", total))) return;
        frame.services().reviews.submit(frame.user(), item.task().id(), scores, text);
        GuiUtil.showInfo(this, "互评已提交，感谢你的评审！");
        dispose();
    }

    private void openAttachment(String path) {
        try {
            java.awt.Desktop.getDesktop().open(java.nio.file.Path.of(path).toFile());
        } catch (Exception ex) {
            GuiUtil.showError(this, "无法打开附件：" + ex.getMessage());
        }
    }

    private static String trim(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d); }
    private static String esc(String s) { return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
}
