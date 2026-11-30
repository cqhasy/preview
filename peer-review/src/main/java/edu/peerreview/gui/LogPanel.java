package edu.peerreview.gui;

import edu.peerreview.dao.LogDao;
import edu.peerreview.util.ValidationUtil;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

/** 教师端：操作日志（任务分配、打分、提交等关键操作）。 */
final class LogPanel extends AbstractPanel {

    private final DefaultTableModel model = GuiUtil.tableModel("时间", "用户", "动作", "详情");
    private final JTable table = new JTable(model);

    LogPanel(MainFrame frame) {
        super(frame);
        JButton refresh = Ui.button("刷新", Icons.get("refresh", Ui.MUTED));
        header("操作日志", "记录登录、分配、打分、提交等关键操作，最新 500 条。同时写入 logs/app.log。", refresh);
        refresh.addActionListener(e -> GuiUtil.safe(this, this::refresh));

        add(Ui.page(Ui.card("最近操作", Ui.scroll(table))), BorderLayout.CENTER);
        Ui.style(table);
        refresh();
    }

    @Override
    void refresh() {
        List<Object[]> rows = new ArrayList<>();
        for (LogDao.Entry e : frame.services().logDao.findRecent(500)) {
            rows.add(new Object[]{ValidationUtil.formatDateTime(e.createdAt()), e.username() == null ? "-" : e.username(),
                    e.action(), e.detail()});
        }
        GuiUtil.fill(model, rows);
    }
}
