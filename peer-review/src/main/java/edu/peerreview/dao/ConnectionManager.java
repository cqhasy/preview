package edu.peerreview.dao;

import edu.peerreview.AppException;
import edu.peerreview.DaoException;
import edu.peerreview.config.AppConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * 数据库连接管理器（第 8 章 JDBC；第 6/9 章 单例模式）。
 * <p>
 * 全局唯一实例，集中保存 URL / 用户名 / 口令，所有 DAO 通过 {@link #open()} 取连接，
 * 通过 {@link #inTransaction(SqlCall)} 获得事务边界（自动 commit / rollback）。
 */
public final class ConnectionManager {

    /** 事务体：抛出 SQLException 时自动回滚。 */
    @FunctionalInterface
    public interface SqlCall<T> {
        T run(Connection c) throws SQLException;
    }

    private static ConnectionManager instance;

    private final String url;
    private final String user;
    private final String password;

    private ConnectionManager(String url, String user, String password, String driver) {
        this.url = url;
        this.user = user;
        this.password = password;
        if (driver != null && !driver.isBlank()) {
            try {
                // JDBC 4+ 会通过 ServiceLoader 自动注册，这里显式加载只是为了让错误更早、更清楚
                Class.forName(driver.trim());
            } catch (ClassNotFoundException e) {
                throw new AppException("找不到 JDBC 驱动类 " + driver + "，请检查依赖", e);
            }
        }
    }

    /** 单例：首次调用时从本地配置文件读取数据库参数。 */
    public static synchronized ConnectionManager getInstance() {
        if (instance == null) {
            AppConfig cfg = AppConfig.getInstance();
            instance = new ConnectionManager(cfg.get("db.url"), cfg.get("db.user"), cfg.get("db.password"),
                    cfg.get("db.driver", null));
        }
        return instance;
    }

    /** 用指定参数替换单例（测试 / 修改设置后重新连接）。 */
    public static synchronized void configure(String url, String user, String password, String driver) {
        instance = new ConnectionManager(url, user, password, driver);
    }

    public String getUrl() { return url; }

    /** 打开一个新连接（DAO 负责 close）。 */
    public Connection open() {
        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new DaoException("无法连接数据库：" + e.getMessage() + "\n请检查 config/app.properties 中的 db.* 配置以及 MySQL 服务是否启动。", e);
        }
    }

    /** JDBC URL 中的数据库名（MySQL：host:port/db?... -> db）；无法解析返回 null。 */
    public String databaseName() {
        int scheme = url.indexOf("://");
        if (scheme < 0 || !url.startsWith("jdbc:mysql")) return null;
        String rest = url.substring(scheme + 3);
        int slash = rest.indexOf('/');
        if (slash < 0) return null;
        int q = rest.indexOf('?');
        String db = q > slash ? rest.substring(slash + 1, q) : rest.substring(slash + 1);
        return db.isBlank() ? null : db;
    }

    /**
     * 连接到 MySQL 服务器但不选择数据库（用于首次启动时 CREATE DATABASE）。
     * 仅支持 jdbc:mysql URL。
     */
    public Connection openServerConnection() {
        String dbName = databaseName();
        if (dbName == null) return open();
        try {
            return DriverManager.getConnection(url.replace("/" + dbName, "/"), user, password);
        } catch (SQLException e) {
            throw new DaoException("无法连接 MySQL 服务器：" + e.getMessage(), e);
        }
    }

    /** 在事务中执行：正常返回则 commit，异常则 rollback 并包装为 DaoException。 */
    public <T> T inTransaction(SqlCall<T> call) {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try {
                T result = call.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                safeRollback(c);
                if (e instanceof RuntimeException re) throw re;
                throw Jdbc.translate((SQLException) e);
            } finally {
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw Jdbc.translate(e);
        }
    }

    /** 测试连接是否可用，返回错误信息或 null（连接失败不抛异常，供启动检查直接展示）。 */
    public String ping() {
        try (Connection c = open(); var st = c.createStatement()) {
            st.execute("SELECT 1");
            return null;
        } catch (SQLException | RuntimeException e) {
            return e.getMessage();
        }
    }

    private static void safeRollback(Connection c) {
        try { c.rollback(); } catch (SQLException ignored) { }
    }
}
