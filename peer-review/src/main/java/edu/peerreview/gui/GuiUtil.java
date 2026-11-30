package edu.peerreview.gui;

import edu.peerreview.AppException;

import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.util.List;

/** GUI 公共小工具：消息框、表格模型、统一异常处理（第 5/7 章）。视觉样式统一由 {@link Ui} 提供。 */
final class GuiUtil {

    private GuiUtil() {}

    /** 统一捕获业务异常并提示，避免异常栈直接暴露给用户。 */
    static void safe(java.awt.Component parent, Runnable action) {
        try {
            action.run();
        } catch (AppException | IllegalArgumentException e) {
            showError(parent, e.getMessage());
        } catch (RuntimeException e) {
            showError(parent, "发生未预期的错误：" + e.getMessage());
            edu.peerreview.util.AppLogger.getInstance().error("GUI 未处理异常", e);
        }
    }

    static void showError(java.awt.Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "错误", JOptionPane.ERROR_MESSAGE);
    }

    static void showInfo(java.awt.Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "提示", JOptionPane.INFORMATION_MESSAGE);
    }

    static boolean confirm(java.awt.Component parent, String msg) {
        return JOptionPane.showConfirmDialog(parent, msg, "确认", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    static String prompt(java.awt.Component parent, String msg, String initial) {
        return JOptionPane.showInputDialog(parent, msg, initial);
    }

    /** 只读表格模型。 */
    static DefaultTableModel tableModel(String... cols) {
        return new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    static void fill(DefaultTableModel model, List<Object[]> rows) {
        model.setRowCount(0);
        for (Object[] r : rows) model.addRow(r);
    }

    /** 表格样式（委托设计系统）。 */
    static void style(JTable table) { Ui.style(table); }
}
