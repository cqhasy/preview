package edu.peerreview.dao;

import edu.peerreview.ConflictException;
import edu.peerreview.DaoException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

/** JDBC 小工具：类型转换与异常翻译（包内可见）。 */
final class Jdbc {

    private Jdbc() {}

    static LocalDateTime getDateTime(ResultSet rs, String col) throws SQLException {
        Timestamp ts = rs.getTimestamp(col);
        return ts == null ? null : ts.toLocalDateTime();
    }

    static void setDateTime(PreparedStatement ps, int idx, LocalDateTime t) throws SQLException {
        if (t == null) ps.setNull(idx, java.sql.Types.TIMESTAMP);
        else ps.setTimestamp(idx, Timestamp.valueOf(t));
    }

    /** 取自增主键。 */
    static int generatedKey(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.getGeneratedKeys()) {
            if (rs.next()) return rs.getInt(1);
        }
        throw new SQLException("数据库未返回自增主键");
    }

    /** SQLException -> 运行时异常；唯一键 / 外键冲突翻译为业务上的 ConflictException（MySQL 23000，H2 23505）。 */
    static RuntimeException translate(SQLException e) {
        String state = e.getSQLState();
        if ("23000".equals(state) || "23505".equals(state)) {
            return new ConflictException("数据冲突（可能违反唯一性约束，如用户名/课程代码重复或重复提交）");
        }
        return new DaoException("数据库操作失败：" + e.getMessage(), e);
    }
}
