package edu.peerreview.gui;

import edu.peerreview.model.User;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 选课学生设置对话框（多选表格）。 */
final class EnrollDialog extends JDialog {

    private final List<Integer> ids = new ArrayList<>();
    private final DefaultTableModel model = GuiUtil.tableModel("学号", "姓名", "用户名");
    private final JTable table = new JTable(model);
    private boolean ok = false;

    private EnrollDialog(Component parent, List<User> allStudents, List<Integer> selectedIds) {
        super(windowOf(parent), "设置选课学生", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Ui.SURFACE);
        root.setBorder(javax.swing.BorderFactory.createEmptyBorder(Ui.S6, Ui.S6, Ui.S4, Ui.S6));

        JLabel hint = Ui.muted("点击行切换选中；按住 Ctrl / Shift 可多选。");
        hint.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, Ui.S3, 0));
        root.add(hint, BorderLayout.NORTH);

        for (User s : allStudents) {
            model.addRow(new Object[]{s.studentNo() == null ? "" : s.studentNo(), s.displayName(), s.username()});
            ids.add(s.id());
        }
        Ui.style(table);
        table.setRowHeight(36);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(120);
        table.getColumnModel().getColumn(2).setMaxWidth(140);
        List<Integer> sel = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) if (selectedIds.contains(ids.get(i))) sel.add(i);
        table.getSelectionModel().clearSelection();
        for (int i : sel) table.getSelectionModel().addSelectionInterval(i, i);
        root.add(Ui.scroll(table), BorderLayout.CENTER);

        JPanel bar = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, Ui.S2, 0));
        bar.setBackground(Ui.SURFACE);
        bar.setBorder(javax.swing.BorderFactory.createEmptyBorder(Ui.S4, 0, 0, 0));
        JButton okBtn = Ui.primary("保存", null);
        JButton cancel = Ui.button("取消", null);
        okBtn.addActionListener(e -> { ok = true; dispose(); });
        cancel.addActionListener(e -> dispose());
        bar.add(cancel);
        bar.add(okBtn);
        root.add(bar, BorderLayout.SOUTH);
        setContentPane(root);
        setSize(520, 560);
        setLocationRelativeTo(parent);
    }

    /** 返回选中的学生 id；取消返回 null。 */
    static List<Integer> show(Component parent, List<User> allStudents, List<Integer> selectedIds) {
        EnrollDialog d = new EnrollDialog(parent, allStudents, selectedIds);
        d.setVisible(true);
        if (!d.ok) return null;
        return Arrays.stream(d.table.getSelectedRows()).mapToObj(r -> d.ids.get(d.table.convertRowIndexToModel(r))).toList();
    }

    private static Window windowOf(Component c) {
        return c == null ? null : SwingUtilities.getWindowAncestor(c);
    }
}
