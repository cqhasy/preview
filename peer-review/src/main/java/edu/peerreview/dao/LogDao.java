package edu.peerreview.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 操作日志 DAO（拓展功能：日志模块，任务分配 / 打分等关键操作落库）。 */
public final class LogDao extends BaseDao {

    /** 日志条目。 */
    public record Entry(int id, Integer userId, String username, String action, String detail, LocalDateTime createdAt) { }

    public void insert(Integer userId, String action, String detail) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO operation_logs(user_id, action, detail, created_at) VALUES (?,?,?,?)")) {
                if (userId == null) ps.setNull(1, java.sql.Types.INTEGER); else ps.setInt(1, userId);
                ps.setString(2, action);
                ps.setString(3, detail == null ? null : (detail.length() > 990 ? detail.substring(0, 990) : detail));
                Jdbc.setDateTime(ps, 4, LocalDateTime.now());
                ps.executeUpdate();
                return null;
            }
        });
    }

    public List<Entry> findRecent(int limit) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT l.id, l.user_id, u.username, l.action, l.detail, l.created_at FROM operation_logs l "
                            + "LEFT JOIN users u ON u.id = l.user_id ORDER BY l.id DESC")) {
                try (ResultSet rs = ps.executeQuery()) {
                    List<Entry> out = new ArrayList<>();
                    while (rs.next() && out.size() < limit) {
                        int uid = rs.getInt("user_id");
                        out.add(new Entry(rs.getInt("id"), rs.wasNull() ? null : uid, rs.getString("username"),
                                rs.getString("action"), rs.getString("detail"), Jdbc.getDateTime(rs, "created_at")));
                    }
                    return out;
                }
            }
        });
    }

    /** 日志模块与业务解耦：写日志失败只记录到文件，不打断业务。 */
    public void safeInsert(Integer userId, String action, String detail) {
        try {
            insert(userId, action, detail);
        } catch (RuntimeException e) {
            edu.peerreview.util.AppLogger.getInstance().warn("写操作日志失败：" + e.getMessage());
        }
    }
}
