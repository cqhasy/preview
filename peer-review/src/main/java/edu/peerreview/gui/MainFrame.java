package edu.peerreview.gui;

import edu.peerreview.model.User;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.miginfocom.swing.MigLayout;

/**
 * 主窗口：左侧导航 + 右侧内容区（参考 Vercel Dashboard / Adobe Spectrum Shell 布局）。
 * 教师端 8 个页面，学生端 3 个页面。
 */
public final class MainFrame extends javax.swing.JFrame {

    private record Page(String key, String icon, String label, AbstractPanel panel) { }

    private final User user;
    private final edu.peerreview.service.Services services = edu.peerreview.service.Services.get();
    private final edu.peerreview.ai.AiService ai = edu.peerreview.ai.AiService.fromConfig(edu.peerreview.config.AppConfig.getInstance());
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final List<Page> pages = new ArrayList<>();
    private final Map<String, Ui.NavItem> navItems = new LinkedHashMap<>();

    public MainFrame(User user) {
        super("AI 辅助课堂同伴互评工具 — " + user.displayName() + (user.isTeacher() ? "（教师）" : "（学生）"));
        this.user = user;
        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setLayout(new BorderLayout());
        setBackground(Ui.BG);
        setJMenuBar(buildMenu());

        if (user.isTeacher()) {
            page("dashboard", "dashboard", "概览", new DashboardPanel(this));
            page("courses", "course", "课程管理", new CoursePanel(this));
            page("assignments", "assignment", "作业与评分细则", new AssignmentPanel(this));
            page("submissions", "inbox", "提交与搜索", new SubmissionPanel(this));
            page("allocation", "shuffle", "互评分配与监控", new AllocationPanel(this));
            page("stats", "chart", "统计与导出", new StatsPanel(this));
            page("logs", "list", "操作日志", new LogPanel(this));
            page("users", "users", "用户管理", new UserPanel(this));
        } else {
            page("dashboard", "dashboard", "概览", new DashboardPanel(this));
            page("mine", "send", "我的提交", new MySubmissionPanel(this));
            page("tasks", "star", "互评任务", new ReviewTaskPanel(this));
        }

        add(buildSidebar(), BorderLayout.WEST);
        content.setBackground(Ui.BG);
        for (Page p : pages) {
            JPanel holder = new JPanel(new BorderLayout());
            holder.setBackground(Ui.BG);
            holder.add(p.panel(), BorderLayout.CENTER);
            JScrollPane sp = Ui.scroll(holder);
            sp.setBorder(new EmptyBorder(0, Ui.S6, Ui.S6, Ui.S6));
            content.add(sp, p.key());
        }
        add(content, BorderLayout.CENTER);
        show("dashboard");

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { exit(); }
        });
        setMinimumSize(new Dimension(1100, 720));
        setSize(1280, 840);
        setLocationRelativeTo(null);
    }

    private void page(String key, String icon, String label, AbstractPanel panel) {
        panel.key = key;
        pages.add(new Page(key, icon, label, panel));
        Ui.NavItem item = Ui.nav(icon, label);
        item.addActionListener(e -> show(key));
        navItems.put(key, item);
    }

    private void show(String key) {
        cards.show(content, key);
        navItems.forEach((k, item) -> item.setActive(k.equals(key)));
        for (Page p : pages) {
            if (p.key().equals(key)) GuiUtil.safe(this, p.panel()::refresh);
        }
    }

    /** 跳转到某个页面（供概览页快捷入口 / 演示模式使用）。 */
    void navigate(String key) { show(key); }

    /** 打开指定页面（演示模式用；键不存在则保持概览）。 */
    public void openPage(String key) {
        for (Page p : pages) if (p.key().equals(key)) { show(key); return; }
    }

    private JComponent buildSidebar() {
        JPanel side = new JPanel();
        side.setLayout(new MigLayout("insets 0, fill, wrap 1", "[grow,fill]", "[shrink 0][shrink 0][grow,fill][shrink 0]"));
        side.setBackground(Ui.SURFACE);
        side.setBorder(new MatteBorder(0, 0, 0, 1, Ui.BORDER));
        side.setPreferredSize(new Dimension(Ui.NAV_WIDTH, 0));

        // 品牌区
        JPanel brand = new JPanel(new BorderLayout());
        brand.setOpaque(false);
        brand.setBorder(new EmptyBorder(Ui.S3, Ui.S4, Ui.S2, Ui.S4));
        JLabel logo = new JLabel(Icons.get("star", Ui.ACCENT));
        logo.setBorder(new EmptyBorder(0, 0, 0, Ui.S3));
        brand.add(logo, BorderLayout.WEST);
        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);
        texts.add(Ui.label("同伴互评", 16f, java.awt.Font.BOLD, Ui.TEXT));
        texts.add(Ui.muted("AI 辅助课堂互评"));
        brand.add(texts, BorderLayout.CENTER);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(brand);

        JLabel section = Ui.muted(user.isTeacher() ? "教师工作台" : "学生学习");
        section.setBorder(new EmptyBorder(Ui.S2, Ui.S4, Ui.S1, Ui.S4));
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(section);

        JPanel nav = new JPanel();
        nav.setLayout(new MigLayout("insets 0 8 0 8, fillx, wrap 1, gapy 2", "[grow,fill]", ""));
        nav.setOpaque(false);
        nav.setBorder(new EmptyBorder(0, Ui.S2, 0, Ui.S2));
        nav.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (Ui.NavItem item : navItems.values()) {
            nav.add(item);
        }
        side.add(nav, "grow");

        // 用户卡片
        JPanel userCard = new JPanel(new BorderLayout());
        userCard.setOpaque(false);
        userCard.setBorder(new CompoundBorder(new MatteBorder(1, 0, 0, 0, Ui.BORDER), new EmptyBorder(Ui.S3, Ui.S4, Ui.S3, Ui.S4)));
        JComponent avatar = Ui.avatar(user.displayName().substring(0, 1), user.isTeacher() ? Ui.ACCENT : Ui.SUCCESS);
        avatar.setPreferredSize(new Dimension(36, 36));
        userCard.add(avatar, BorderLayout.WEST);
        JPanel info = new JPanel();
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.setOpaque(false);
        info.setBorder(new EmptyBorder(0, Ui.S3, 0, 0));
        info.add(Ui.label(user.displayName(), 14f, java.awt.Font.BOLD, Ui.TEXT));
        info.add(Ui.muted(user.isTeacher() ? "教师 · " + user.username()
                : "学生 · " + (user.studentNo() == null ? user.username() : user.studentNo())));
        userCard.add(info, BorderLayout.CENTER);
        JButton logout = Ui.iconButton("logout", "注销 / 切换账号");
        logout.addActionListener(e -> logout());
        userCard.add(logout, BorderLayout.EAST);
        side.add(userCard);
        return side;
    }

    User user() { return user; }
    edu.peerreview.service.Services services() { return services; }
    edu.peerreview.ai.AiService ai() { return ai; }

    void logout() {
        dispose();
        edu.peerreview.App.showLogin();
    }

    void exit() {
        if (GuiUtil.confirm(this, "确定退出程序吗？")) System.exit(0);
    }

    private JMenuBar buildMenu() {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("文件");
        JMenuItem logout = new JMenuItem("注销 / 切换账号");
        logout.addActionListener(e -> logout());
        JMenuItem exit = new JMenuItem("退出");
        exit.addActionListener(e -> exit());
        file.add(logout);
        file.add(exit);
        JMenu help = new JMenu("帮助");
        JMenuItem about = new JMenuItem("关于");
        about.addActionListener(e -> GuiUtil.showInfo(this,
                "AI 辅助课堂同伴互评工具 1.0\n《软件构造》课程设计\n\nAI 只提供参考意见，不打分、不替学生写评语。"));
        JMenuItem settings = new JMenuItem("配置文件位置");
        settings.addActionListener(e -> GuiUtil.showInfo(this,
                "配置文件：" + edu.peerreview.config.AppConfig.getInstance().getFile().toAbsolutePath()
                        + "\n日志文件：" + new java.io.File(edu.peerreview.config.AppConfig.getInstance().get("log.file", "logs/app.log")).getAbsolutePath()));
        help.add(about);
        help.add(settings);
        bar.add(file);
        bar.add(help);
        return bar;
    }
}
