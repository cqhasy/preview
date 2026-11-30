package edu.peerreview.gui;

import edu.peerreview.model.Course;
import edu.peerreview.model.User;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

/** 教师端：课程管理（增删改、选课学生）。 */
final class CoursePanel extends AbstractPanel {

    private final DefaultTableModel model = GuiUtil.tableModel("课程代码", "课程名称", "学期", "学生数", "描述");
    private final JTable table = new JTable(model);
    private final List<Course> current = new ArrayList<>();

    CoursePanel(MainFrame frame) {
        super(frame);
        JButton add = Ui.primary("新增课程", Icons.get("plus", java.awt.Color.WHITE));
        JButton edit = Ui.button("编辑", Icons.get("edit", Ui.MUTED));
        JButton enroll = Ui.button("选课学生", Icons.get("users", Ui.MUTED));
        JButton delete = Ui.danger("删除", Icons.get("trash", Ui.DANGER));
        header("课程管理", "创建课程并把学生选入课程，学生才能看到课程下的作业。", delete, enroll, edit, add);

        add(Ui.page(Ui.card("我的课程", Ui.scroll(table))), BorderLayout.CENTER);
        Ui.style(table);

        add.addActionListener(e -> GuiUtil.safe(this, () -> edit(null)));
        edit.addActionListener(e -> GuiUtil.safe(this, () -> { Course c = selected(); if (c != null) edit(c); }));
        delete.addActionListener(e -> GuiUtil.safe(this, () -> {
            Course c = selected();
            if (c != null && GuiUtil.confirm(this, "删除课程 " + c.code() + " ？")) {
                frame.services().courses.delete(frame.user(), c.id());
                refresh();
            }
        }));
        enroll.addActionListener(e -> GuiUtil.safe(this, () -> {
            Course c = selected();
            if (c == null) return;
            var svc = frame.services();
            List<User> students = svc.userDao.findByRole(edu.peerreview.model.Role.STUDENT);
            List<Integer> chosen = EnrollDialog.show(this, students, svc.courses.studentIds(c.id()));
            if (chosen != null) {
                svc.courses.setStudents(frame.user(), c.id(), chosen);
                refresh();
            }
        }));
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent ev) {
                if (ev.getClickCount() == 2) GuiUtil.safe(CoursePanel.this, () -> { Course c = selected(); if (c != null) edit(c); });
            }
        });
        refresh();
        if ("course".equals(System.getProperty("pr.demo.dialog"))) javax.swing.SwingUtilities.invokeLater(() -> edit(null));
    }

    private void edit(Course c) {
        String[] v = FormDialog.show(this, c == null ? "新增课程" : "编辑课程", List.of(
                FormDialog.Field.text("课程代码（字母数字，如 CS2101）", c == null ? "" : c.code()),
                FormDialog.Field.text("课程名称", c == null ? "" : c.name()),
                FormDialog.Field.text("学期（如 2026 秋）", c == null ? "" : c.semester()),
                FormDialog.Field.area("课程描述", c == null ? "" : c.description())));
        if (v == null) return;
        frame.services().courses.save(frame.user(), new Course(c == null ? 0 : c.id(), v[0], v[1], frame.user().id(),
                "", v[2], v[3], null, 0));
        refresh();
    }

    private Course selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            GuiUtil.showInfo(this, "请先选择课程");
            return null;
        }
        return current.get(table.convertRowIndexToModel(row));
    }

    @Override
    void refresh() {
        current.clear();
        List<Object[]> rows = new ArrayList<>();
        for (Course c : frame.services().courses.listForTeacher(frame.user())) {
            current.add(c);
            rows.add(new Object[]{c.code(), c.name(), c.semester(), c.studentCount(), c.description()});
        }
        GuiUtil.fill(model, rows);
    }
}
