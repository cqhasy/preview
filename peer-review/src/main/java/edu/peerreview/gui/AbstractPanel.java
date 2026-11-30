package edu.peerreview.gui;

import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.BorderLayout;

/** 面板基类：持有主窗口引用，提供页头与刷新钩子。 */
abstract class AbstractPanel extends JPanel {
    protected final MainFrame frame;
    String key;

    AbstractPanel(MainFrame frame) {
        this.frame = frame;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBackground(Ui.BG);
    }

    /** 重新加载数据（切换到该页时调用）。 */
    abstract void refresh();

    /** 页头：标题 + 说明 + 右侧操作。 */
    protected void header(String title, String subtitle, JComponent... actions) {
        add(Ui.pageHeader(title, subtitle, actions), BorderLayout.NORTH);
    }
}
