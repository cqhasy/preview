package edu.peerreview.dao;

import edu.peerreview.model.ReviewRecord;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 互评记录表 DAO（记录 + 各维度得分在同一事务中保存）。 */
public final class ReviewRecordDao extends BaseDao {

    private static final String SELECT =
            "SELECT r.id, r.task_id, r.submission_id, r.reviewer_id, u.display_name AS reviewer_name, r.total_score, "
            + "r.comment, r.created_at FROM review_records r JOIN users u ON u.id = r.reviewer_id ";

    public List<ReviewRecord> findBySubmission(int submissionId) {
        return withScores(find(SELECT + "WHERE r.submission_id = ? ORDER BY r.id", submissionId));
    }

    public List<ReviewRecord> findByAssignment(int assignmentId) {
        return withScores(find(SELECT + "WHERE r.submission_id IN (SELECT id FROM submissions WHERE assignment_id = ?) ORDER BY r.id",
                assignmentId));
    }

    public List<ReviewRecord> findByReviewer(int reviewerId) {
        return withScores(find(SELECT + "WHERE r.reviewer_id = ? ORDER BY r.id DESC", reviewerId));
    }

    public Optional<ReviewRecord> findByTask(int taskId) {
        List<ReviewRecord> l = withScores(find(SELECT + "WHERE r.task_id = ?", taskId));
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    /** 新增互评记录与各维度得分，并在同一事务中把任务置为已完成（保证状态与记录一致）。 */
    public ReviewRecord insert(ReviewRecord r) {
        return tx(c -> {
            int id;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO review_records(task_id, submission_id, reviewer_id, total_score, comment, created_at) VALUES (?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, r.taskId());
                ps.setInt(2, r.submissionId());
                ps.setInt(3, r.reviewerId());
                ps.setDouble(4, r.totalScore());
                ps.setString(5, r.comment());
                Jdbc.setDateTime(ps, 6, r.createdAt());
                ps.executeUpdate();
                id = Jdbc.generatedKey(ps);
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO review_scores(review_id, rubric_item_id, score) VALUES (?,?,?)")) {
                for (Map.Entry<Integer, Double> e : r.scoresByRubricItemId().entrySet()) {
                    ps.setInt(1, id);
                    ps.setInt(2, e.getKey());
                    ps.setDouble(3, e.getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE review_tasks SET status = 'COMPLETED' WHERE id = ? AND status = 'PENDING'")) {
                ps.setInt(1, r.taskId());
                ps.executeUpdate();
            }
            return new ReviewRecord(id, r.taskId(), r.submissionId(), r.reviewerId(), r.reviewerName(), r.totalScore(),
                    r.comment(), r.scoresByRubricItemId(), r.createdAt());
        });
    }

    private List<ReviewRecord> find(String sql, int param) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, param);
                try (ResultSet rs = ps.executeQuery()) {
                    List<ReviewRecord> out = new ArrayList<>();
                    while (rs.next()) {
                        out.add(new ReviewRecord(rs.getInt("id"), rs.getInt("task_id"), rs.getInt("submission_id"),
                                rs.getInt("reviewer_id"), rs.getString("reviewer_name"), rs.getDouble("total_score"),
                                rs.getString("comment"), Map.of(), Jdbc.getDateTime(rs, "created_at")));
                    }
                    return out;
                }
            }
        });
    }

    private List<ReviewRecord> withScores(List<ReviewRecord> records) {
        if (records.isEmpty()) return records;
        return query(c -> {
            java.util.Map<Integer, Map<Integer, Double>> scores = new java.util.HashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT review_id, rubric_item_id, score FROM review_scores WHERE review_id = ?")) {
                for (ReviewRecord r : records) {
                    ps.setInt(1, r.id());
                    try (ResultSet rs = ps.executeQuery()) {
                        Map<Integer, Double> m = new LinkedHashMap<>();
                        while (rs.next()) m.put(rs.getInt("rubric_item_id"), rs.getDouble("score"));
                        scores.put(r.id(), m);
                    }
                }
            }
            List<ReviewRecord> out = new ArrayList<>();
            for (ReviewRecord r : records) {
                out.add(new ReviewRecord(r.id(), r.taskId(), r.submissionId(), r.reviewerId(), r.reviewerName(),
                        r.totalScore(), r.comment(), scores.getOrDefault(r.id(), Map.of()), r.createdAt()));
            }
            return out;
        });
    }
}
