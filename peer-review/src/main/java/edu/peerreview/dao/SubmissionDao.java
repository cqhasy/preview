package edu.peerreview.dao;

import edu.peerreview.model.Submission;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 作业提交表 DAO。 */
public final class SubmissionDao extends BaseDao {

    private static final String SELECT =
            "SELECT s.id, s.assignment_id, a.title AS assignment_title, s.student_id, u.display_name AS student_name, "
            + "s.content, s.attachment_path, s.submitted_at "
            + "FROM submissions s JOIN assignments a ON a.id = s.assignment_id JOIN users u ON u.id = s.student_id ";

    public List<Submission> findByAssignment(int assignmentId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE s.assignment_id = ? ORDER BY s.submitted_at, s.id")) {
                ps.setInt(1, assignmentId);
                try (ResultSet rs = ps.executeQuery()) { return list(rs); }
            }
        });
    }

    public List<Submission> findByStudent(int studentId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE s.student_id = ? ORDER BY s.submitted_at DESC")) {
                ps.setInt(1, studentId);
                try (ResultSet rs = ps.executeQuery()) { return list(rs); }
            }
        });
    }

    public List<Submission> findByCourse(int courseId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE a.course_id = ? ORDER BY s.id")) {
                ps.setInt(1, courseId);
                try (ResultSet rs = ps.executeQuery()) { return list(rs); }
            }
        });
    }

    public Optional<Submission> findById(int id) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE s.id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public Optional<Submission> findByAssignmentAndStudent(int assignmentId, int studentId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE s.assignment_id = ? AND s.student_id = ?")) {
                ps.setInt(1, assignmentId);
                ps.setInt(2, studentId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public Submission insert(Submission s) {
        return tx(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO submissions(assignment_id, student_id, content, attachment_path, submitted_at) VALUES (?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, s.assignmentId());
                ps.setInt(2, s.studentId());
                ps.setString(3, s.content());
                ps.setString(4, s.attachmentPath());
                Jdbc.setDateTime(ps, 5, s.submittedAt());
                ps.executeUpdate();
                return new Submission(Jdbc.generatedKey(ps), s.assignmentId(), s.assignmentTitle(), s.studentId(),
                        s.studentName(), s.content(), s.attachmentPath(), s.submittedAt());
            }
        });
    }

    /** 允许学生在截止前更新自己的提交内容。 */
    public void update(int id, String content, String attachmentPath) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE submissions SET content = ?, attachment_path = ?, submitted_at = ? WHERE id = ?")) {
                ps.setString(1, content);
                ps.setString(2, attachmentPath);
                Jdbc.setDateTime(ps, 3, java.time.LocalDateTime.now());
                ps.setInt(4, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void delete(int id) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM submissions WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    private static Submission map(ResultSet rs) throws SQLException {
        return new Submission(rs.getInt("id"), rs.getInt("assignment_id"), rs.getString("assignment_title"),
                rs.getInt("student_id"), rs.getString("student_name"), rs.getString("content"),
                rs.getString("attachment_path"), Jdbc.getDateTime(rs, "submitted_at"));
    }

    private static List<Submission> list(ResultSet rs) throws SQLException {
        List<Submission> out = new ArrayList<>();
        while (rs.next()) out.add(map(rs));
        return out;
    }
}
