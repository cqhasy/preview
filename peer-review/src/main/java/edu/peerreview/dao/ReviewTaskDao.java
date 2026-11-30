package edu.peerreview.dao;

import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.TaskStatus;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 互评任务表 DAO。 */
public final class ReviewTaskDao extends BaseDao {

    private static final String SELECT =
            "SELECT t.id, t.assignment_id, a.title AS assignment_title, a.blind_review, t.submission_id, t.reviewer_id, "
            + "u.display_name AS reviewer_name, t.status, t.created_at "
            + "FROM review_tasks t JOIN assignments a ON a.id = t.assignment_id JOIN users u ON u.id = t.reviewer_id ";

    public List<ReviewTask> findByAssignment(int assignmentId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE t.assignment_id = ? ORDER BY t.submission_id, t.id")) {
                ps.setInt(1, assignmentId);
                try (ResultSet rs = ps.executeQuery()) { return list(rs); }
            }
        });
    }

    public List<ReviewTask> findByReviewer(int reviewerId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE t.reviewer_id = ? ORDER BY t.status, t.id")) {
                ps.setInt(1, reviewerId);
                try (ResultSet rs = ps.executeQuery()) { return list(rs); }
            }
        });
    }

    public Optional<ReviewTask> findById(int id) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE t.id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public boolean exists(int submissionId, int reviewerId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM review_tasks WHERE submission_id = ? AND reviewer_id = ?")) {
                ps.setInt(1, submissionId);
                ps.setInt(2, reviewerId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1) > 0;
                }
            }
        });
    }

    /** 某作业中每位评审人当前的任务数（用于负载均衡分配）。 */
    public java.util.Map<Integer, Integer> countByReviewer(int assignmentId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT reviewer_id, COUNT(*) FROM review_tasks WHERE assignment_id = ? GROUP BY reviewer_id")) {
                ps.setInt(1, assignmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    java.util.Map<Integer, Integer> out = new java.util.HashMap<>();
                    while (rs.next()) out.put(rs.getInt(1), rs.getInt(2));
                    return out;
                }
            }
        });
    }

    /** 批量新增任务（事务）。 */
    public List<ReviewTask> insertBatch(List<ReviewTask> tasks) {
        if (tasks.isEmpty()) return List.of();
        return tx(c -> {
            List<ReviewTask> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO review_tasks(assignment_id, submission_id, reviewer_id, status, created_at) VALUES (?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                for (ReviewTask t : tasks) {
                    ps.setInt(1, t.assignmentId());
                    ps.setInt(2, t.submissionId());
                    ps.setInt(3, t.reviewerId());
                    ps.setString(4, t.status().name());
                    Jdbc.setDateTime(ps, 5, t.createdAt());
                    ps.addBatch();
                }
                ps.executeBatch();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    for (ReviewTask t : tasks) {
                        rs.next();
                        out.add(new ReviewTask(rs.getInt(1), t.assignmentId(), t.assignmentTitle(), t.blindReview(),
                                t.submissionId(), t.reviewerId(), t.reviewerName(), t.status(), t.createdAt()));
                    }
                }
            }
            return out;
        });
    }

    /** 状态流转：PENDING -> COMPLETED。 */
    public void updateStatus(int id, TaskStatus status) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE review_tasks SET status = ? WHERE id = ?")) {
                ps.setString(1, status.name());
                ps.setInt(2, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void deleteByAssignment(int assignmentId) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM review_tasks WHERE assignment_id = ? AND status = ?")) {
                ps.setInt(1, assignmentId);
                ps.setString(2, TaskStatus.PENDING.name());
                ps.executeUpdate();
                return null;
            }
        });
    }

    private static ReviewTask map(ResultSet rs) throws SQLException {
        return new ReviewTask(rs.getInt("id"), rs.getInt("assignment_id"), rs.getString("assignment_title"),
                rs.getBoolean("blind_review"), rs.getInt("submission_id"), rs.getInt("reviewer_id"),
                rs.getString("reviewer_name"), TaskStatus.fromString(rs.getString("status")), Jdbc.getDateTime(rs, "created_at"));
    }

    private static List<ReviewTask> list(ResultSet rs) throws SQLException {
        List<ReviewTask> out = new ArrayList<>();
        while (rs.next()) out.add(map(rs));
        return out;
    }
}
