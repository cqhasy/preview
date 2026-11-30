package edu.peerreview.dao;

import edu.peerreview.model.Course;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 课程表 DAO（含选课关系）。 */
public final class CourseDao extends BaseDao {

    private static final String SELECT =
            "SELECT c.id, c.code, c.name, c.teacher_id, u.display_name AS teacher_name, c.semester, c.description, c.created_at, "
            + "(SELECT COUNT(*) FROM course_students cs WHERE cs.course_id = c.id) AS student_count "
            + "FROM courses c JOIN users u ON u.id = c.teacher_id ";

    public List<Course> findByTeacher(int teacherId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE c.teacher_id = ? ORDER BY c.id")) {
                ps.setInt(1, teacherId);
                try (ResultSet rs = ps.executeQuery()) { return list(rs); }
            }
        });
    }

    public List<Course> findByStudent(int studentId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT +
                    "WHERE c.id IN (SELECT course_id FROM course_students WHERE student_id = ?) ORDER BY c.id")) {
                ps.setInt(1, studentId);
                try (ResultSet rs = ps.executeQuery()) { return list(rs); }
            }
        });
    }

    public Optional<Course> findById(int id) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE c.id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public Course insert(Course course) {
        return tx(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO courses(code, name, teacher_id, semester, description) VALUES (?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                bind(ps, course);
                ps.executeUpdate();
                return new Course(Jdbc.generatedKey(ps), course.code(), course.name(), course.teacherId(), "",
                        course.semester(), course.description(), null, 0);
            }
        });
    }

    public void update(Course course) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE courses SET code=?, name=?, semester=?, description=? WHERE id=? AND teacher_id=?")) {
                ps.setString(1, course.code());
                ps.setString(2, course.name());
                ps.setString(3, course.semester());
                ps.setString(4, course.description());
                ps.setInt(5, course.id());
                ps.setInt(6, course.teacherId());
                ps.executeUpdate();
                return null;
            }
        });
    }

    /** 删除课程（course_students 由外键级联删除）。 */
    public void delete(int id) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM courses WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public List<Integer> findStudentIds(int courseId) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT student_id FROM course_students WHERE course_id = ? ORDER BY student_id")) {
                ps.setInt(1, courseId);
                try (ResultSet rs = ps.executeQuery()) {
                    List<Integer> out = new ArrayList<>();
                    while (rs.next()) out.add(rs.getInt(1));
                    return out;
                }
            }
        });
    }

    /** 覆盖式设置选课学生。 */
    public void setStudents(int courseId, List<Integer> studentIds) {
        txVoid(c -> {
            try (PreparedStatement del = c.prepareStatement("DELETE FROM course_students WHERE course_id = ?")) {
                del.setInt(1, courseId);
                del.executeUpdate();
            }
            try (PreparedStatement ins = c.prepareStatement(
                    "INSERT INTO course_students(course_id, student_id) VALUES (?,?)")) {
                for (int sid : studentIds) {
                    ins.setInt(1, courseId);
                    ins.setInt(2, sid);
                    ins.addBatch();
                }
                ins.executeBatch();
            }
            return null;
        });
    }

    private static void bind(PreparedStatement ps, Course course) throws SQLException {
        ps.setString(1, course.code());
        ps.setString(2, course.name());
        ps.setInt(3, course.teacherId());
        ps.setString(4, course.semester());
        ps.setString(5, course.description());
    }

    private static Course map(ResultSet rs) throws SQLException {
        return new Course(rs.getInt("id"), rs.getString("code"), rs.getString("name"), rs.getInt("teacher_id"),
                rs.getString("teacher_name"), rs.getString("semester"), rs.getString("description"),
                Jdbc.getDateTime(rs, "created_at"), rs.getInt("student_count"));
    }

    private static List<Course> list(ResultSet rs) throws SQLException {
        List<Course> out = new ArrayList<>();
        while (rs.next()) out.add(map(rs));
        return out;
    }
}
