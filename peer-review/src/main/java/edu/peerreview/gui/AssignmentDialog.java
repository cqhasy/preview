package edu.peerreview.gui;

import edu.peerreview.model.Assignment;
import edu.peerreview.model.Course;
import edu.peerreview.model.RubricItem;
import edu.peerreview.service.AssignmentService;
import edu.peerreview.util.ValidationUtil;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/** 作业编辑对话框：基本信息 + 动态多维度评分细则表 + 附件。 */
final class AssignmentDialog extends JDialog {

    private final JTextField title = new JTextField(30);
    private final JTextArea description = new JTextArea(5, 40);
    private final JCheckBox blind = new JCheckBox("开启盲评（评审人看不到作者姓名）");
    private final JSpinner n = new JSpinner(new SpinnerNumberModel(3, 1, 20, 1));
    private final JTextField open = new JTextField(16);
    private final JTextField deadline = new JTextField(16);
    private final JLabel attachmentLabel = Ui.muted("无");
    private final DefaultTableModel rubricModel = new DefaultTableModel(new String[]{"维度名称", "说明", "权重 (%)", "最低分", "最高分"}, 0) {
        @Override public Class<?> getColumnClass(int c) { return c >= 2 ? Double.class : String.class; }
    };
    private final JTable rubricTable = new JTable(rubricModel);
    private String attachmentPath;
    private Assignment result;

    private AssignmentDialog(Component parent, Course course, Assignment existing) {
        super(SwingOwner.of(parent), existing == null ? "新增作业" : "编辑作业", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Ui.SURFACE);

        JPanel head = new JPanel(new GridBagLayout());
        head.setBackground(Ui.SURFACE);
        head.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER),
                javax.swing.BorderFactory.createEmptyBorder(Ui.S4, Ui.S6, Ui.S4, Ui.S6)));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(0, 0, 2, 0);
        g.anchor = GridBagConstraints.WEST;
        head.add(Ui.h1(existing == null ? "新增作业" : "编辑作业"), g);
        g.gridy = 1;
        head.add(Ui.muted("课程：" + course.name() + "　·　评分维度可动态增删，权重按比例折算"), g);
        root.add(head, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Ui.SURFACE);
        form.setBorder(javax.swing.BorderFactory.createEmptyBorder(Ui.S4, Ui.S6, Ui.S4, Ui.S6));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 0, 0);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        int y = 0;
        if (existing != null) {
            title.setText(existing.title());
            description.setText(existing.description());
            blind.setSelected(existing.blindReview());
            n.setValue(existing.reviewsPerSubmission());
            open.setText(existing.reviewOpenTime() == null ? "" : existing.reviewOpenTime().format(ValidationUtil.DATE_TIME_FORMAT));
            deadline.setText(existing.reviewDeadline() == null ? "" : existing.reviewDeadline().format(ValidationUtil.DATE_TIME_FORMAT));
            attachmentPath = existing.attachmentPath();
            attachmentLabel.setText(attachmentPath == null ? "无" : java.nio.file.Path.of(attachmentPath).getFileName().toString());
        }
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setFont(Ui.font(14f, Font.PLAIN));

        c.gridy = y++; form.add(Ui.fieldLabel("作业名称"), c);
        c.gridy = y++; form.add(title, c);
        c.insets = new Insets(Ui.S3, 0, 0, 0);
        c.gridy = y++; form.add(Ui.fieldLabel("作业描述 / 要求"), c);
        c.gridy = y++; form.add(new JScrollPane(description), c);

        JPanel row = new JPanel(new GridBagLayout());
        row.setOpaque(false);
        GridBagConstraints r = new GridBagConstraints();
        r.insets = new Insets(0, Ui.S6, 0, 0);
        r.anchor = GridBagConstraints.WEST;
        r.gridx = 0;
        r.gridy = 0;
        row.add(Ui.fieldLabel("每份作业评审人数 N"), r);
        r.gridy = 1;
        n.setPreferredSize(new Dimension(90, 36));
        row.add(n, r);
        r.gridx = 1;
        r.gridy = 0;
        row.add(Ui.fieldLabel("互评开启时间（可空）"), r);
        r.gridy = 1;
        open.putClientProperty("JComponent.placeholderText", "yyyy-MM-dd HH:mm");
        row.add(open, r);
        r.gridx = 2;
        r.gridy = 0;
        row.add(Ui.fieldLabel("互评截止时间（可空）"), r);
        r.gridy = 1;
        deadline.putClientProperty("JComponent.placeholderText", "yyyy-MM-dd HH:mm");
        row.add(deadline, r);
        c.gridy = y++;
        form.add(row, c);

        JPanel flags = new JPanel(new FlowLayout(FlowLayout.LEFT, Ui.S6, 0));
        flags.setOpaque(false);
        blind.setBackground(Ui.SURFACE);
        blind.setFont(Ui.font(14f, Font.PLAIN));
        flags.add(blind);
        JButton choose = Ui.button("选择附件（可选）", Icons.get("link", Ui.MUTED));
        choose.addActionListener(ev -> chooseAttachment());
        flags.add(choose);
        flags.add(attachmentLabel);
        c.gridy = y++;
        form.add(flags, c);

        c.insets = new Insets(Ui.S4, 0, Ui.S2, 0);
        c.gridy = y++;
        form.add(Ui.h2("评分细则"), c);

        rubricTable.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        rubricTable.setRowHeight(38);
        rubricTable.setFont(Ui.font(14f, Font.PLAIN));
        rubricTable.getTableHeader().setFont(Ui.font(12.5f, Font.BOLD));
        if (existing != null) {
            for (RubricItem item : existing.rubricItems()) {
                rubricModel.addRow(new Object[]{item.name(), item.description(), item.weight(), item.minScore(), item.maxScore()});
            }
        }
        if (rubricModel.getRowCount() == 0) {
            rubricModel.addRow(new Object[]{"完整性", "是否覆盖全部要求环节", 40.0, 0.0, 100.0});
            rubricModel.addRow(new Object[]{"规范性", "结构、命名、注释是否规范", 30.0, 0.0, 100.0});
            rubricModel.addRow(new Object[]{"创新性", "是否有独立思考与改进", 30.0, 0.0, 100.0});
        }
        JScrollPane sp = Ui.scroll(rubricTable);
        sp.setPreferredSize(new Dimension(0, 200));
        c.gridy = y++;
        form.add(sp, c);

        JButton addRow = Ui.button("添加维度", Icons.get("plus", Ui.MUTED));
        JButton removeRow = Ui.danger("删除选中维度", Icons.get("trash", Ui.DANGER));
        addRow.addActionListener(ev -> rubricModel.addRow(new Object[]{"新维度", "", 10.0, 0.0, 100.0}));
        removeRow.addActionListener(ev -> {
            int r0 = rubricTable.getSelectedRow();
            if (r0 >= 0) rubricModel.removeRow(r0);
        });
        JPanel rows = new JPanel(new FlowLayout(FlowLayout.LEFT, Ui.S2, 0));
        rows.setOpaque(false);
        rows.setBorder(javax.swing.BorderFactory.createEmptyBorder(Ui.S2, 0, 0, 0));
        rows.add(addRow);
        rows.add(removeRow);
        rows.add(Ui.muted("权重不必等于 100，系统按比例折算；分值区间决定打分范围。"));
        c.gridy = y++;
        form.add(rows, c);

        root.add(Ui.scroll(form), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, Ui.S2, 0));
        buttons.setBackground(Ui.SURFACE);
        buttons.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                javax.swing.BorderFactory.createEmptyBorder(Ui.S3, Ui.S6, Ui.S3, Ui.S6)));
        JButton ok = Ui.primary("保存", null);
        JButton cancel = Ui.button("取消", null);
        ok.addActionListener(ev -> GuiUtil.safe(this, () -> save(existing, course)));
        cancel.addActionListener(ev -> dispose());
        buttons.add(cancel);
        buttons.add(ok);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(ok);
        setSize(960, 820);
        setLocationRelativeTo(parent);
    }

    private void chooseAttachment() {
        javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
        fc.setFileSelectionMode(javax.swing.JFileChooser.FILES_ONLY);
        if (fc.showOpenDialog(this) == javax.swing.JFileChooser.APPROVE_OPTION) {
            attachmentPath = fc.getSelectedFile().toPath().toString();
            attachmentLabel.setText(fc.getSelectedFile().getName());
            attachmentLabel.setForeground(Ui.ACCENT);
        }
    }

    private void save(Assignment existing, Course course) {
        List<RubricItem> items = new ArrayList<>();
        for (int r = 0; r < rubricModel.getRowCount(); r++) {
            String name = String.valueOf(rubricModel.getValueAt(r, 0)).trim();
            String desc = String.valueOf(rubricModel.getValueAt(r, 1)).trim();
            double w = number(rubricModel.getValueAt(r, 2), "第 " + (r + 1) + " 行权重");
            double min = number(rubricModel.getValueAt(r, 3), "第 " + (r + 1) + " 行最低分");
            double max = number(rubricModel.getValueAt(r, 4), "第 " + (r + 1) + " 行最高分");
            items.add(new RubricItem(0, 0, r + 1, name, desc, w, min, max));
        }
        AssignmentService.validateRubric(items);
        Assignment a = new Assignment(existing == null ? 0 : existing.id(), course.id(), course.name(), title.getText(),
                description.getText(), blind.isSelected(), (int) n.getValue(),
                ValidationUtil.parseDateTime(open.getText(), "互评开启时间"),
                ValidationUtil.parseDateTime(deadline.getText(), "互评截止时间"),
                attachmentPath, null, items);
        result = a;
        dispose();
    }

    private static double number(Object v, String what) {
        try {
            return Double.parseDouble(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(what + "必须是数字");
        }
    }

    /** 返回填好的作业对象（未校验课程归属，由业务层完成）；取消返回 null。 */
    static Assignment show(Component parent, Course course, Assignment existing) {
        AssignmentDialog d = new AssignmentDialog(parent, course, existing);
        d.setVisible(true);
        if (d.result == null) return null;
        if (existing != null && d.attachmentPath == null) d.attachmentPath = existing.attachmentPath();
        return d.result;
    }

    private static final class SwingOwner {
        static java.awt.Window of(Component c) { return c == null ? null : SwingUtilities.getWindowAncestor(c); }
    }
}
