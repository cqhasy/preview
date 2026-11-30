package edu.peerreview;

import edu.peerreview.DaoException;
import edu.peerreview.config.AppConfig;
import edu.peerreview.dao.ConnectionManager;
import edu.peerreview.dao.DbInitializer;
import edu.peerreview.gui.LoginDialog;
import edu.peerreview.gui.MainFrame;
import edu.peerreview.model.User;
import edu.peerreview.util.AppLogger;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.util.Optional;

/**
 * 程序入口（第 5 章 多模块集成）。
 * 启动顺序：读取本地配置 -> 初始化日志 -> 检查数据库 -> 建表/示例数据 -> 登录窗口。
 */
public final class App {

    private App() {}

    public static void main(String[] args) {
        AppConfig cfg = AppConfig.getInstance();
        AppLogger.getInstance().configure(cfg.get("log.file", "logs/app.log"), cfg.get("log.level", "INFO"), true);
        AppLogger.getInstance().info("程序启动，配置文件：" + cfg.getFile().toAbsolutePath());
        SwingUtilities.invokeLater(App::start);
    }

    static void start() {
        try {
            setLookAndFeel();
            // 先建库建表（首次启动自动 CREATE DATABASE），再用 ping 确认连接
            String report = DbInitializer.initFromConfig();
            if (!report.isBlank()) AppLogger.getInstance().info(report);
            String err = ConnectionManager.getInstance().ping();
            if (err != null) {
                showDatabaseError(err);
                return;
            }
        } catch (DaoException e) {
            AppLogger.getInstance().error("数据库不可用", e);
            showDatabaseError(e.getMessage());
            return;
        } catch (AppException | IllegalArgumentException e) {
            AppLogger.getInstance().error("启动失败", e);
            JOptionPane.showMessageDialog(null, "启动失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
            return;
        } catch (java.awt.HeadlessException e) {
            AppLogger.getInstance().error("无图形环境，无法启动桌面界面", e);
            System.exit(2);
        }
        showLogin();
    }

    private static void showDatabaseError(String detail) {
        JOptionPane.showMessageDialog(null,
                "无法连接数据库：\n" + detail
                        + "\n\n请检查：\n1. MySQL 服务是否已启动\n2. config/app.properties 中的 db.url / db.user / db.password 是否正确"
                        + "\n\n配置文件：" + AppConfig.getInstance().getFile().toAbsolutePath(),
                "数据库连接失败", JOptionPane.ERROR_MESSAGE);
    }

    /** 显示登录窗口，成功后打开主界面（注销后可再次调用）。 */
    public static void showLogin() {
        Optional<User> u = demoUser();
        if (u.isEmpty()) {
            try {
                u = new LoginDialog(null).showLogin();
            } catch (java.awt.HeadlessException e) {
                AppLogger.getInstance().error("当前环境没有图形显示（headless），无法启动桌面界面", e);
                System.err.println("无法启动图形界面：请在不带 -Djava.awt.headless=true 的桌面环境中运行。");
                System.exit(2);
                return;
            }
        }
        u.ifPresent(user -> {
            MainFrame frame = new MainFrame(user);
            frame.setVisible(true);
            frame.openPage(System.getProperty("pr.demo.tab", "dashboard"));
        });
        if (u.isEmpty()) System.exit(0);
    }

    /** 演示 / 截图模式：-Dpr.demo=teacher 直接以该账号进入（仍需数据库中存在该账号），便于自动化演示。 */
    private static Optional<User> demoUser() {
        String name = System.getProperty("pr.demo");
        if (name == null || name.isBlank()) return Optional.empty();
        Optional<User> u = edu.peerreview.service.Services.get().userDao.findByUsername(name.trim());
        AppLogger.getInstance().info("演示模式：以 " + name + " 登录");
        return u;
    }

    private static void setLookAndFeel() {
        try {
            // 第 7/9 章：复用 FlatLaf 外观框架；以下覆盖项参考 Vercel Geist：小圆角、细焦点环、强调蓝
            javax.swing.UIManager.put("Button.arc", 8);
            javax.swing.UIManager.put("TextComponent.arc", 8);
            javax.swing.UIManager.put("Component.arc", 8);
            javax.swing.UIManager.put("Component.focusWidth", 2);
            javax.swing.UIManager.put("Component.innerFocusWidth", 0);
            javax.swing.UIManager.put("Component.accentColor", edu.peerreview.gui.Ui.ACCENT);
            javax.swing.UIManager.put("ScrollBar.showButtons", false);
            javax.swing.UIManager.put("ScrollBar.width", 10);
            javax.swing.UIManager.put("TabbedPane.selectedBackground", edu.peerreview.gui.Ui.ACCENT_SOFT);
            javax.swing.UIManager.put("Table.selectionBackground", edu.peerreview.gui.Ui.ACCENT_SOFT);
            javax.swing.UIManager.put("Table.selectionForeground", edu.peerreview.gui.Ui.TEXT);
            javax.swing.UIManager.put("Table.rowHeight", 40);
            javax.swing.UIManager.put("OptionPane.messageFont", edu.peerreview.gui.Ui.font(14f, java.awt.Font.PLAIN));
            com.formdev.flatlaf.FlatLightLaf.setup();
        } catch (Exception e) {
            AppLogger.getInstance().warn("FlatLaf 不可用，退回系统 LookAndFeel：" + e.getMessage());
            try {
                javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ex) {
                AppLogger.getInstance().warn("使用默认 LookAndFeel：" + ex.getMessage());
            }
        }
    }
}
