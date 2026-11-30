package edu.peerreview.dao;

import edu.peerreview.model.Assignment;
import edu.peerreview.model.RubricItem;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 作业表 DAO（含评分细则，二者在同一事务中维护）。 */
public final class AssignmentDao extends BaseDao {

    private static final String SELECT =
            "SELECT a.id, a.course_id, c.name AS course_name, a.title, a.description, a.blind_review, "
            + "a.reviews_per_submission, a.review_open_time, a.review_deadline, a.attachment_path, a.created_at "
            + "FROM assignments a JOIN courses c ON c.id = a.course_id ";

    public List<Assignment> findByCourse(int courseId) {
        List<Assignment> out = query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE a.course_id = ? ORDER BY a.id")) {
                ps.setInt(1, courseId);
                try (ResultSet rs = ps.executeQuery()) { return list(rs); }
            }
        });
        return withRubrics(out);
    }

    /** 学生可见的作业：其所在课程的全部作业。 */
    public List<Assignment> findByStudent(int studentId) {
        List<Assignment> out = query(c -> {
            String sql = SELECT + "WHERE a.course_id IN (SELECT course_id FROM course_students WHERE student_id = ?) "
                    + "ORDER BY a.course_id, a.id";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, studentId);
                try (ResultSet rs = ps.executeQuery()) { return list(rs); }
            }
        });
        return withRubrics(out);
    }

    public Optional<Assignment> findById(int id) {
        Optional<Assignment> a = query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE a.id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs, List.of())) : Optional.empty();
                }
            }
        });
        return a.map(x -> withRubrics(List.of(x)).get(0));
    }

    /** 新增作业 + 评分细则（事务）。 */
    public Assignment insert(Assignment a) {
        return tx(c -> {
            int id;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO assignments(course_id, title, description, blind_review, reviews_per_submission, "
                            + "review_open_time, review_deadline, attachment_path) VALUES (?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                bind(ps, a);
                ps.executeUpdate();
                id = Jdbc.generatedKey(ps);
            }
            insertRubrics(c, id, a.rubricItems());
            return new Assignment(id, a.courseId(), a.courseName(), a.title(), a.description(), a.blindReview(),
                    a.reviewsPerSubmission(), a.reviewOpenTime(), a.reviewDeadline(), a.attachmentPath(), null,
                    a.rubricItems());
        });
    }

    /** 更新作业：策略为“先删后插”评分细则，保证 seq 与 id 同步。评分细则已被互评引用时请使用 {@link #updateBasic}。 */
    public void update(Assignment a) {
        txVoid(c -> {
            updateBasicRow(c, a);
            try (PreparedStatement del = c.prepareStatement("DELETE FROM rubric_items WHERE assignment_id = ?")) {
                del.setInt(1, a.id());
                del.executeUpdate();
            }
            insertRubrics(c, a.id(), a.rubricItems());
            return null;
        });
    }

    /** 只更新基本信息，不触碰评分细则（已有互评记录时使用）。 */
    public void updateBasic(Assignment a) {
        txVoid(c -> {
            updateBasicRow(c, a);
            return null;
        });
    }

    private void updateBasicRow(java.sql.Connection c, Assignment a) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE assignments SET course_id=?, title=?, description=?, blind_review=?, reviews_per_submission=?, "
                        + "review_open_time=?, review_deadline=?, attachment_path=? WHERE id=?")) {
            bind(ps, a);
            ps.setInt(9, a.id());
            ps.executeUpdate();
        }
    }

    public void delete(int id) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM assignments WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public int countSubmissions(int assignmentId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM submissions WHERE assignment_id = ?")) {
                ps.setInt(1, assignmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        });
    }

    private static void bind(PreparedStatement ps, Assignment a) throws SQLException {
        ps.setInt(1, a.courseId());
        ps.setString(2, a.title());
        ps.setString(3, a.description());
        ps.setBoolean(4, a.blindReview());
        ps.setInt(5, a.reviewsPerSubmission());
        Jdbc.setDateTime(ps, 6, a.reviewOpenTime());
        Jdbc.setDateTime(ps, 7, a.reviewDeadline());
        ps.setString(8, a.attachmentPath());
    }

    private static void insertRubrics(java.sql.Connection c, int assignmentId, List<RubricItem> items) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO rubric_items(assignment_id, seq, name, description, weight, min_score, max_score) VALUES (?,?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            int seq = 1;
            for (RubricItem r : items) {
                ps.setInt(1, assignmentId);
                ps.setInt(2, seq++);
                ps.setString(3, r.name());
                ps.setString(4, r.description());
                ps.setDouble(5, r.weight());
                ps.setDouble(6, r.minScore());
                ps.setDouble(7, r.maxScore());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private List<Assignment> withRubrics(List<Assignment> assignments) {
        if (assignments.isEmpty()) return assignments;
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, assignment_id, seq, name, description, weight, min_score, max_score "
                            + "FROM rubric_items WHERE assignment_id = ? ORDER BY seq")) {
                java.util.Map<Integer, List<RubricItem>> byAssignment = new java.util.HashMap<>();
                for (Assignment a : assignments) {
                    ps.setInt(1, a.id());
                    try (ResultSet rs = ps.executeQuery()) {
                        List<RubricItem> items = new ArrayList<>();
                        while (rs.next()) {
                            items.add(new RubricItem(rs.getInt("id"), rs.getInt("assignment_id"), rs.getInt("seq"),
                                    rs.getString("name"), rs.getString("description"), rs.getDouble("weight"),
                                    rs.getDouble("min_score"), rs.getDouble("max_score")));
                        }
                        byAssignment.put(a.id(), items);
                    }
                }
                List<Assignment> out = new ArrayList<>();
                for (Assignment a : assignments) out.add(copy(a, byAssignment.getOrDefault(a.id(), List.of())));
                return out;
            }
        });
    }

    private static Assignment copy(Assignment a, List<RubricItem> items) {
        return new Assignment(a.id(), a.courseId(), a.courseName(), a.title(), a.description(), a.blindReview(),
                a.reviewsPerSubmission(), a.reviewOpenTime(), a.reviewDeadline(), a.attachmentPath(), a.createdAt(), items);
    }

    private static Assignment map(ResultSet rs, List<RubricItem> items) throws SQLException {
        return new Assignment(rs.getInt("id"), rs.getInt("course_id"), rs.getString("course_name"), rs.getString("title"),
                rs.getString("description"), rs.getBoolean("blind_review"), rs.getInt("reviews_per_submission"),
                Jdbc.getDateTime(rs, "review_open_time"), Jdbc.getDateTime(rs, "review_deadline"),
                rs.getString("attachment_path"), Jdbc.getDateTime(rs, "created_at"), items);
    }

    private static List<Assignment> list(ResultSet rs) throws SQLException {
        List<Assignment> out = new ArrayList<>();
        while (rs.next()) out.add(map(rs, List.of()));
        return out;
    }
}
