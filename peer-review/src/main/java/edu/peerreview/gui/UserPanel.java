package edu.peerreview.gui;

import edu.peerreview.model.User;
import edu.peerreview.util.ValidationUtil;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

/** 教师端：用户管理（新增学生、重置口令、删除）。 */
final class UserPanel extends AbstractPanel {

    private final DefaultTableModel model = GuiUtil.tableModel("用户名", "姓名", "角色", "学号", "创建时间");
    private final JTable table = new JTable(model);
    private final List<User> current = new ArrayList<>();

    UserPanel(MainFrame frame) {
        super(frame);
        JButton add = Ui.primary("新增学生", Icons.get("plus", java.awt.Color.WHITE));
        JButton reset = Ui.button("重置口令", Icons.get("edit", Ui.MUTED));
        JButton delete = Ui.danger("删除用户", Icons.get("trash", Ui.DANGER));
        header("用户管理", "维护教师 / 学生账号。口令以散列保存，忘记口令时由教师重置。", delete, reset, add);

        add(Ui.page(Ui.card("全部账号", Ui.scroll(table))), BorderLayout.CENTER);
        Ui.style(table);

        add.addActionListener(e -> GuiUtil.safe(this, this::addStudent));
        reset.addActionListener(e -> GuiUtil.safe(this, this::resetPassword));
        delete.addActionListener(e -> GuiUtil.safe(this, this::deleteUser));
        refresh();
    }

    private void addStudent() {
        String[] v = FormDialog.show(this, "新增学生账号", List.of(
                FormDialog.Field.text("用户名（3~20 位字母数字下划线）", ""),
                FormDialog.Field.password("口令（至少 6 位）"),
                FormDialog.Field.text("姓名", ""),
                FormDialog.Field.text("学号", "")));
        if (v == null) return;
        frame.services().auth.addStudent(frame.user(), v[0], v[1], v[2], v[3]);
        refresh();
        GuiUtil.showInfo(this, "已新增学生账号：" + v[0]);
    }

    private void resetPassword() {
        User u = selected();
        if (u == null) return;
        String pwd = GuiUtil.prompt(this, "为 " + u.username() + " 输入新口令（至少 6 位）：", "123456");
        if (pwd == null) return;
        frame.services().auth.resetPassword(frame.user(), u.id(), pwd);
        GuiUtil.showInfo(this, "口令已重置");
    }

    private void deleteUser() {
        User u = selected();
        if (u == null) return;
        if (!GuiUtil.confirm(this, "确定删除用户 " + u.username() + " 吗？")) return;
        frame.services().auth.delete(frame.user(), u.id());
        refresh();
    }

    private User selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            GuiUtil.showInfo(this, "请先在表格中选择一行");
            return null;
        }
        return current.get(table.convertRowIndexToModel(row));
    }

    @Override
    void refresh() {
        current.clear();
        List<Object[]> rows = new ArrayList<>();
        for (User u : frame.services().userDao.findAll()) {
            current.add(u);
            rows.add(new Object[]{u.username(), u.displayName(), u.isTeacher() ? "教师" : "学生",
                    u.studentNo() == null ? "" : u.studentNo(), ValidationUtil.formatDateTime(u.createdAt())});
        }
        GuiUtil.fill(model, rows);
    }
}
