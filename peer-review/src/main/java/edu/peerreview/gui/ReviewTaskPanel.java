package edu.peerreview.gui;

import edu.peerreview.model.ReviewTask;
import edu.peerreview.util.ValidationUtil;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

/** 学生端：互评任务列表（待互评 / 已完成），打开打分评审窗口。 */
final class ReviewTaskPanel extends AbstractPanel {

    private final JComboBox<String> filter = new JComboBox<>(new String[]{"全部任务", "待互评", "已完成互评"});
    private final DefaultTableModel model = GuiUtil.tableModel("作业", "提交", "盲评", "状态", "分配时间");
    private final JTable table = new JTable(model);
    private List<ReviewTask> tasks = List.of();

    ReviewTaskPanel(MainFrame frame) {
        super(frame);
        filter.setPreferredSize(new java.awt.Dimension(150, 36));
        JButton open = Ui.primary("打开评审", Icons.get("eye", java.awt.Color.WHITE));
        JButton refresh = Ui.button("刷新", Icons.get("refresh", Ui.MUTED));
        header("互评任务", "这里是你被分配到的互评任务。双击任务或点击“打开评审”进入打分页面；AI 意见仅供参考，分数与评语由你决定。",
                refresh, open);
        JPanel bar = Ui.toolbar(Ui.fieldLabel("任务状态"), filter);
        bar.setBorder(new javax.swing.border.EmptyBorder(Ui.S1, Ui.S6, Ui.S2, Ui.S6));
        add(bar, BorderLayout.NORTH);

        add(Ui.page(Ui.card("我的任务", Ui.scroll(table))), BorderLayout.CENTER);
        Ui.style(table);

        filter.addActionListener(e -> GuiUtil.safe(this, this::reload));
        open.addActionListener(e -> GuiUtil.safe(this, this::open));
        refresh.addActionListener(e -> GuiUtil.safe(this, this::refresh));
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent ev) {
                if (ev.getClickCount() == 2) GuiUtil.safe(ReviewTaskPanel.this, ReviewTaskPanel.this::open);
            }
        });
        refresh();
        // 演示 / 截图模式：-Dpr.demo.openTask=true 自动打开第一条任务的评审窗口
        if (Boolean.getBoolean("pr.demo.openTask") && !tasks.isEmpty()) {
            javax.swing.SwingUtilities.invokeLater(() -> { table.setRowSelectionInterval(0, 0); open(); });
        }
    }

    private void open() {
        int row = table.getSelectedRow();
        if (row < 0) {
            GuiUtil.showInfo(this, "请先选择任务");
            return;
        }
        ReviewTask t = tasks.get(table.convertRowIndexToModel(row));
        new ReviewDialog(frame, t.id()).setVisible(true);
        reload();
    }

    private void reload() {
        int idx = filter.getSelectedIndex();
        List<String> specs = idx == 1 ? List.of("status=PENDING") : idx == 2 ? List.of("status=COMPLETED") : List.of();
        tasks = frame.services().reviews.tasksFor(frame.user(), specs);
        List<Object[]> rows = new ArrayList<>();
        for (ReviewTask t : tasks) {
            rows.add(new Object[]{t.assignmentTitle(), "提交 #" + t.submissionId(), t.blindReview() ? "盲评" : "实名",
                    t.status().label(), ValidationUtil.formatDateTime(t.createdAt())});
        }
        GuiUtil.fill(model, rows);
    }

    @Override
    void refresh() {
        reload();
    }
}
