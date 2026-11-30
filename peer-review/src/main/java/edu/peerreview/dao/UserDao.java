package edu.peerreview.dao;

import edu.peerreview.model.Role;
import edu.peerreview.model.User;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 用户表 DAO（第 8 章 JDBC CRUD）。 */
public final class UserDao extends BaseDao {

    private static final String COLS = "id, username, password_hash, display_name, role, student_no, created_at";

    public Optional<User> findById(int id) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM users WHERE id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public Optional<User> findByUsername(String username) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM users WHERE username = ?")) {
                ps.setString(1, username);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    public List<User> findAll() {
        return query(c -> {
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT " + COLS + " FROM users ORDER BY role, id")) {
                return list(rs);
            }
        });
    }

    public List<User> findByRole(Role role) {
        return query(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM users WHERE role = ? ORDER BY id")) {
                ps.setString(1, role.name());
                try (ResultSet rs = ps.executeQuery()) {
                    return list(rs);
                }
            }
        });
    }

    public List<User> findStudentsByCourse(int courseId) {
        return query(c -> {
            String sql = "SELECT u." + COLS.replace(", ", ", u.") + " FROM users u "
                    + "JOIN course_students cs ON cs.student_id = u.id WHERE cs.course_id = ? ORDER BY u.id";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, courseId);
                try (ResultSet rs = ps.executeQuery()) {
                    return list(rs);
                }
            }
        });
    }

    /** 新增用户，返回带自增 id 的用户。 */
    public User insert(User u) {
        return tx(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO users(username, password_hash, display_name, role, student_no) VALUES (?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, u.username());
                ps.setString(2, u.passwordHash());
                ps.setString(3, u.displayName());
                ps.setString(4, u.role().name());
                ps.setString(5, u.studentNo());
                ps.executeUpdate();
                return new User(Jdbc.generatedKey(ps), u.username(), u.passwordHash(), u.displayName(),
                        u.role(), u.studentNo(), null);
            }
        });
    }

    public void updateProfile(int id, String displayName, String studentNo) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE users SET display_name = ?, student_no = ? WHERE id = ?")) {
                ps.setString(1, displayName);
                ps.setString(2, studentNo);
                ps.setInt(3, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void updatePassword(int id, String passwordHash) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE users SET password_hash = ? WHERE id = ?")) {
                ps.setString(1, passwordHash);
                ps.setInt(2, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    public void delete(int id) {
        txVoid(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM users WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
                return null;
            }
        });
    }

    private static User map(ResultSet rs) throws SQLException {
        return new User(rs.getInt("id"), rs.getString("username"), rs.getString("password_hash"),
                rs.getString("display_name"), Role.fromString(rs.getString("role")), rs.getString("student_no"),
                Jdbc.getDateTime(rs, "created_at"));
    }

    private static List<User> list(ResultSet rs) throws SQLException {
        List<User> out = new ArrayList<>();
        while (rs.next()) out.add(map(rs));
        return out;
    }
}
