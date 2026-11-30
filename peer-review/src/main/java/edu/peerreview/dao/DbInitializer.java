package edu.peerreview.dao;

import edu.peerreview.DaoException;
import edu.peerreview.config.AppConfig;
import edu.peerreview.util.AppLogger;
import edu.peerreview.util.FileUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 建表与示例数据导入（第 8 章）。
 * 读取 classpath 下的 db/schema.sql（和可选的 db/seed.sql），逐条执行。
 * 为同时兼容 MySQL 与 H2（测试），跳过 CREATE DATABASE / USE 语句。
 */
public final class DbInitializer {

    private DbInitializer() {}

    /** 初始化：建表；seed=true 且 users 表为空时导入示例数据。返回描述信息。 */
    public static String init(boolean seed) {
        StringBuilder report = new StringBuilder();
        ConnectionManager cm = ConnectionManager.getInstance();
        try (Connection c = openOrCreateDatabase(cm)) {
            executeScript(c, "/db/schema.sql");
            report.append("数据库表结构就绪。\n");
            if (seed && isTableEmpty(c, "users")) {
                executeScript(c, "/db/seed.sql");
                report.append("已导入示例数据（教师 teacher / 学生 s01~s06，口令 123456）。\n");
            }
        } catch (SQLException e) {
            throw Jdbc.translate(e);
        }
        AppLogger.getInstance().info("数据库初始化完成：" + report.toString().replace('\n', ' '));
        return report.toString();
    }

    /**
     * 首次启动时目标数据库可能尚不存在（MySQL 错误 1049）：
     * 先连到服务器执行 CREATE DATABASE IF NOT EXISTS，再重新连接。
     */
    private static Connection openOrCreateDatabase(ConnectionManager cm) throws SQLException {
        try {
            return cm.open();
        } catch (DaoException first) {
            String db = cm.databaseName();
            if (db == null || !isUnknownDatabase(first)) throw first;
            AppLogger.getInstance().info("数据库 " + db + " 不存在，尝试创建");
            try (Connection server = cm.openServerConnection(); Statement st = server.createStatement()) {
                st.execute("CREATE DATABASE IF NOT EXISTS " + db + " DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            }
            return cm.open();
        }
    }

    private static boolean isUnknownDatabase(DaoException e) {
        Throwable t = e.getCause();
        while (t != null) {
            if (t instanceof SQLException sql && sql.getErrorCode() == 1049) return true;
            t = t.getCause();
        }
        return false;
    }

    /** 仅在配置允许时初始化（程序启动入口调用）。 */
    public static String initFromConfig() {
        AppConfig cfg = AppConfig.getInstance();
        if (!cfg.getBoolean("db.init-schema", true)) return "";
        return init(cfg.getBoolean("db.seed", false));
    }

    private static boolean isTableEmpty(Connection c, String table) throws SQLException {
        try (Statement st = c.createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getLong(1) == 0;
        }
    }

    static void executeScript(Connection c, String resource) throws SQLException {
        String script = FileUtil.readResource(resource);
        try (Statement st = c.createStatement()) {
            for (String sql : split(script)) {
                st.execute(sql);
            }
        }
    }

    /** 按分号切分，去掉注释行与 CREATE DATABASE / USE 语句。 */
    static java.util.List<String> split(String script) {
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String raw : script.split("\n")) {
            String line = raw;
            int idx = line.indexOf("--");
            if (idx >= 0) line = line.substring(0, idx);
            cur.append(line).append('\n');
            if (line.trim().endsWith(";")) {
                addStatement(out, cur.toString());
                cur.setLength(0);
            }
        }
        if (!cur.toString().isBlank()) addStatement(out, cur.toString());
        return out;
    }

    private static void addStatement(java.util.List<String> out, String s) {
        String t = s.trim();
        if (t.endsWith(";")) t = t.substring(0, t.length() - 1).trim();
        String upper = t.toUpperCase();
        if (t.isEmpty() || upper.startsWith("CREATE DATABASE") || upper.startsWith("USE ")) return;
        out.add(t);
    }
}
