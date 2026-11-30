package edu.peerreview.gui;

import edu.peerreview.model.User;
import edu.peerreview.service.Services;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Optional;

/** 登录窗口：左侧品牌说明 + 右侧表单卡片，主按钮通栏（教师 / 学生 统一入口）。 */
public final class LoginDialog extends JDialog {

    private static final int BRAND_DARK = 0x1E1E22;

    private Optional<User> user = Optional.empty();
    private final JTextField username = new JTextField(18);
    private final JPasswordField password = new JPasswordField(18);
    private final JButton login = Ui.primary("登录", null);

    public LoginDialog(java.awt.Frame owner) {
        super(owner, "登录 — AI 辅助同伴互评", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new GridBagLayout());
        root.setBackground(Ui.BG);
        root.add(card());
        setContentPane(root);

        Runnable doLogin = () -> GuiUtil.safe(this, () -> {
            User u = Services.get().auth.login(username.getText(), new String(password.getPassword()));
            user = Optional.of(u);
            dispose();
        });
        login.addActionListener(e -> doLogin.run());
        password.addActionListener(e -> doLogin.run());
        getRootPane().setDefaultButton(login);
        getRootPane().registerKeyboardAction(e -> dispose(),
                javax.swing.KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);

        setPreferredSize(new Dimension(980, 620));
        pack();
        setLocationRelativeTo(owner);
    }

    private JComponent card() {
        Ui.RoundedPanel card = new Ui.RoundedPanel(Ui.SURFACE, Ui.BORDER, 16);
        card.setLayout(new BorderLayout());
        card.setPreferredSize(new Dimension(900, 520));
        card.add(brand(), BorderLayout.WEST);
        card.add(form(), BorderLayout.CENTER);
        return card;
    }

    /** 左侧品牌区：深色底 + 一句产品承诺。 */
    private JComponent brand() {
        JPanel brand = new JPanel(new GridBagLayout());
        brand.setBackground(new java.awt.Color(BRAND_DARK));
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        g.insets = new Insets(0, 40, 0, 40);
        g.gridy = 0;
        brand.add(new JLabel(Icons.get("star", Ui.ACCENT)), g);
        g.gridy = 1;
        g.insets = new Insets(16, 40, 0, 40);
        brand.add(Ui.label("同伴互评", 30f, Font.BOLD, java.awt.Color.WHITE), g);
        g.gridy = 2;
        g.insets = new Insets(20, 40, 0, 40);
        brand.add(Ui.label("<html>AI 依据评分细则给出参考意见，<br/>打分权与评语始终在学生手中。</html>",
                15f, Font.PLAIN, new java.awt.Color(0xE4E4E7)), g);
        g.gridy = 3;
        g.weighty = 1;
        g.anchor = GridBagConstraints.SOUTHWEST;
        g.insets = new Insets(24, 40, 32, 40);
        brand.add(Ui.label("<html><font color='#8B8B93'>自定义加权评分细则 · 盲评 · 随机分配 · 成绩导出</font></html>",
                12.5f, Font.PLAIN, Ui.MUTED), g);
        brand.setPreferredSize(new Dimension(400, 0));
        return brand;
    }

    /** 右侧表单：标签在上、输入通栏、主按钮通栏。 */
    private JComponent form() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Ui.SURFACE);
        form.setBorder(javax.swing.BorderFactory.createEmptyBorder(56, 56, 48, 56));
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.gridx = 0;
        c.insets = new Insets(0, 0, 0, 0);

        c.gridy = 0;
        form.add(Ui.h1("登录"), c);
        c.gridy = 1;
        c.insets = new Insets(6, 0, 0, 0);
        form.add(Ui.muted("使用教师或学生账号继续"), c);

        c.gridy = 2;
        c.insets = new Insets(32, 0, 6, 0);
        form.add(Ui.fieldLabel("用户名"), c);
        c.gridy = 3;
        c.insets = new Insets(0, 0, 0, 0);
        username.putClientProperty("JComponent.placeholderText", "如 teacher 或 s01");
        username.putClientProperty("JTextField.showClearButton", true);
        form.add(username, c);

        c.gridy = 4;
        c.insets = new Insets(16, 0, 6, 0);
        form.add(Ui.fieldLabel("口令"), c);
        c.gridy = 5;
        c.insets = new Insets(0, 0, 0, 0);
        form.add(password, c);

        c.gridy = 6;
        c.insets = new Insets(28, 0, 0, 0);
        form.add(login, c);

        c.gridy = 7;
        c.insets = new Insets(16, 0, 0, 0);
        JLabel hint = Ui.muted("示例账号：teacher / s01 ~ s06　口令 123456");
        hint.setHorizontalAlignment(SwingConstants.CENTER);
        form.add(hint, c);

        c.gridy = 8;
        c.weighty = 1;
        c.anchor = GridBagConstraints.SOUTH;
        c.insets = new Insets(24, 0, 0, 0);
        JLabel foot = Ui.muted("《软件构造》课程设计 · Java Swing + FlatLaf");
        foot.setHorizontalAlignment(SwingConstants.CENTER);
        form.add(foot, c);
        return form;
    }

    /** 显示对话框并返回登录用户（取消则为空）。 */
    public Optional<User> showLogin() {
        username.setText("");
        password.setText("");
        javax.swing.SwingUtilities.invokeLater(username::requestFocusInWindow);
        setVisible(true);
        return user;
    }
}
