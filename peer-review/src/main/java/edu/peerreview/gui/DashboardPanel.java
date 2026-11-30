package edu.peerreview.gui;

import edu.peerreview.model.Assignment;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.TaskStatus;
import edu.peerreview.util.ValidationUtil;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import net.miginfocom.swing.MigLayout;

/** 概览：关键指标 + 使用流程 + 最近操作（教师）。学生看到自己的任务与提交指标。 */
final class DashboardPanel extends AbstractPanel {

    private final JPanel metrics = new JPanel();
    private final DefaultTableModel logModel = GuiUtil.tableModel("时间", "用户", "动作", "详情");

    DashboardPanel(MainFrame frame) {
        super(frame);
        metrics.setLayout(new MigLayout("insets 0, fillx, wrap " + (frame.user().isTeacher() ? "4" : "3")
                + ", gap " + Ui.S4, "[grow,fill]", ""));
        metrics.setOpaque(false);
        header("概览", frame.user().isTeacher()
                ? "欢迎使用同伴互评工具。按“课程 → 作业 → 提交 → 分配 → 统计”的顺序组织一次互评。"
                : "欢迎回来！在“我的提交”完成作业，在“互评任务”为同学打分写评语。AI 意见仅供参考。");
        JPanel body = new JPanel();
        body.setLayout(new javax.swing.BoxLayout(body, javax.swing.BoxLayout.Y_AXIS));
        body.setOpaque(false);
        body.setBorder(new javax.swing.border.EmptyBorder(Ui.S2, Ui.S6, Ui.S4, Ui.S6));
        metrics.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        body.add(metrics);
        body.add(Box.createVerticalStrut(Ui.S4));
        body.add(lower());
        add(body, BorderLayout.CENTER);
        refresh();
    }

    private JComponent lower() {
        JPanel row = new JPanel(new MigLayout("insets 0, fill, gap " + Ui.S4,
                "[grow,fill][grow,fill]", "[grow,fill]"));
        row.setOpaque(false);
        JTable logs = new JTable(logModel);
        logs.setRowHeight(36);
        JPanel right = Ui.card("最近操作", Ui.scroll(logs));
        row.add(guide(), "grow");
        row.add(right, "grow");
        return row;
    }

    private JComponent guide() {
        JPanel card = new Ui.RoundedPanel(Ui.SURFACE, Ui.BORDER, Ui.RADIUS);
        card.setLayout(new BorderLayout());
        card.setBorder(new javax.swing.border.EmptyBorder(Ui.S4, Ui.S4, Ui.S4, Ui.S4));
        card.add(Ui.h2("使用流程"), BorderLayout.NORTH);
        JPanel steps = new JPanel();
        steps.setLayout(new javax.swing.BoxLayout(steps, javax.swing.BoxLayout.Y_AXIS));
        steps.setOpaque(false);
        String[][] items = frame.user().isTeacher() ? new String[][]{
                {"1", "创建课程并选入学生", "courses"},
                {"2", "布置作业，定义评分维度与权重，选择是否盲评", "assignments"},
                {"3", "学生提交后，随机分配互评任务", "allocation"},
                {"4", "查看平均 / 最高 / 最低分并导出 CSV", "stats"}} : new String[][]{
                {"1", "在“我的提交”填写作业文本，可附文档", "mine"},
                {"2", "在“互评任务”打开待评任务，先看 AI 参考意见", "tasks"},
                {"3", "逐项打分、撰写评语并提交", "tasks"},
                {"4", "已完成任务可回看，不能修改", "tasks"}};
        for (String[] it : items) {
            JPanel line = new JPanel(new BorderLayout());
            line.setOpaque(false);
            line.setBorder(new javax.swing.border.EmptyBorder(Ui.S2, 0, Ui.S2, 0));
            JButton go = Ui.button(it[1], Icons.get("link", Ui.ACCENT));
            go.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
            go.addActionListener(e -> frame.navigate(it[2]));
            line.add(Ui.label(it[0], 16f, java.awt.Font.BOLD, Ui.ACCENT), BorderLayout.WEST);
            line.add(go, BorderLayout.CENTER);
            steps.add(line);
        }
        card.add(steps, BorderLayout.CENTER);
        return card;
    }

    @Override
    void refresh() {
        var svc = frame.services();
        metrics.removeAll();
        if (frame.user().isTeacher()) {
            var courses = svc.courses.listForTeacher(frame.user());
            int assignments = 0, submissions = 0, pending = 0;
            for (var c : courses) {
                for (Assignment a : svc.assignments.listForCourse(frame.user(), c.id())) {
                    assignments++;
                    submissions += svc.submissionDao.findByAssignment(a.id()).size();
                    for (ReviewTask t : svc.reviewTaskDao.findByAssignment(a.id())) if (t.status() == TaskStatus.PENDING) pending++;
                }
            }
            metrics.add(Ui.metric(String.valueOf(courses.size()), "课程"));
            metrics.add(Ui.metric(String.valueOf(assignments), "作业"));
            metrics.add(Ui.metric(String.valueOf(submissions), "提交"));
            metrics.add(Ui.metric(String.valueOf(pending), "待互评任务"));
            List<Object[]> rows = new ArrayList<>();
            for (var e : svc.logDao.findRecent(8)) {
                rows.add(new Object[]{ValidationUtil.formatDateTime(e.createdAt()), e.username() == null ? "-" : e.username(),
                        actionLabel(e.action()), e.detail()});
            }
            GuiUtil.fill(logModel, rows);
        } else {
            var tasks = svc.reviews.tasksFor(frame.user(), List.of());
            long pending = tasks.stream().filter(t -> t.status() == TaskStatus.PENDING).count();
            int mine = svc.submissions.listForStudent(frame.user().id()).size();
            metrics.add(Ui.metric(String.valueOf(pending), "待互评任务"));
            metrics.add(Ui.metric(String.valueOf(tasks.size() - pending), "已完成互评"));
            metrics.add(Ui.metric(String.valueOf(mine), "我的提交"));
            logModel.setRowCount(0);
        }
        metrics.revalidate();
        metrics.repaint();
    }

    /** 把日志动作代码翻译成用户可读的中文。 */
    static String actionLabel(String action) {
        if (action == null) return "";
        return switch (action) {
            case "LOGIN" -> "登录";
            case "USER_CREATE" -> "新增学生";
            case "USER_DELETE" -> "删除用户";
            case "PASSWORD_RESET" -> "重置口令";
            case "COURSE_CREATE" -> "新增课程";
            case "COURSE_UPDATE" -> "编辑课程";
            case "COURSE_DELETE" -> "删除课程";
            case "COURSE_ENROLL" -> "设置选课";
            case "ASSIGNMENT_CREATE" -> "布置作业";
            case "ASSIGNMENT_UPDATE" -> "编辑作业";
            case "ASSIGNMENT_DELETE" -> "删除作业";
            case "BLIND_TOGGLE" -> "切换匿名互评";
            case "SUBMIT" -> "提交作业";
            case "SUBMIT_UPDATE" -> "更新提交";
            case "SUBMISSION_DELETE" -> "删除提交";
            case "ALLOCATE" -> "分配互评任务";
            case "REALLOCATE" -> "重新分配任务";
            case "REVIEW_SUBMIT" -> "提交互评";
            default -> action;
        };
    }
}
