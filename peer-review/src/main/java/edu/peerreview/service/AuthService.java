package edu.peerreview.service;

import edu.peerreview.AuthException;
import edu.peerreview.ConflictException;
import edu.peerreview.ValidationException;
import edu.peerreview.dao.LogDao;
import edu.peerreview.dao.UserDao;
import edu.peerreview.model.Role;
import edu.peerreview.model.User;
import edu.peerreview.util.FileUtil;
import edu.peerreview.util.ValidationUtil;

/** 认证与账号管理。口令以 SHA-256 散列保存，登录失败统一提示，防止用户名枚举。 */
public final class AuthService {

    private static final int MIN_PASSWORD = 6;

    private final UserDao users;
    private final LogDao logs;

    AuthService(UserDao users, LogDao logs) {
        this.users = users;
        this.logs = logs;
    }

    public User login(String username, String password) {
        ValidationUtil.requireNonBlank(username, "用户名");
        ValidationUtil.requireNonBlank(password, "口令");
        User u = users.findByUsername(username.trim()).orElse(null);
        String hash = FileUtil.sha256(password);
        if (u == null || !u.passwordHash().equalsIgnoreCase(hash)) {
            throw new AuthException("用户名或口令错误");
        }
        logs.safeInsert(u.id(), "LOGIN", "登录系统");
        return u;
    }

    /** 教师新增学生账号。 */
    public User addStudent(User teacher, String username, String password, String displayName, String studentNo) {
        requireTeacher(teacher);
        ValidationUtil.requireUsername(username);
        requirePassword(password);
        ValidationUtil.requireNonBlank(displayName, "姓名");
        if (users.findByUsername(username.trim()).isPresent()) {
            throw new ConflictException("用户名已存在：" + username);
        }
        User created = users.insert(new User(0, username.trim(), FileUtil.sha256(password), displayName.trim(),
                Role.STUDENT, studentNo == null || studentNo.isBlank() ? null : studentNo.trim(), null));
        logs.safeInsert(teacher.id(), "USER_CREATE", "新增学生账号 " + created.username());
        return created;
    }

    /** 教师重置任意账号口令；学生只能改自己的。 */
    public void resetPassword(User operator, int userId, String newPassword) {
        requirePassword(newPassword);
        if (!operator.isTeacher() && operator.id() != userId) {
            throw new AuthException("只能修改自己的口令");
        }
        User target = users.findById(userId).orElseThrow(() -> new ValidationException("用户不存在：" + userId));
        users.updatePassword(userId, FileUtil.sha256(newPassword));
        logs.safeInsert(operator.id(), "PASSWORD_RESET", "重置口令：" + target.username());
    }

    public void delete(User teacher, int userId) {
        requireTeacher(teacher);
        if (userId == teacher.id()) throw new ConflictException("不能删除当前登录账号");
        users.findById(userId).orElseThrow(() -> new ValidationException("用户不存在：" + userId));
        try {
            users.delete(userId);
        } catch (ConflictException e) {
            throw new ConflictException("该用户存在课程/提交/互评关联数据，不能删除");
        }
        logs.safeInsert(teacher.id(), "USER_DELETE", "删除用户 id=" + userId);
    }

    public static void requireTeacher(User user) {
        if (user == null || !user.isTeacher()) throw new AuthException("该操作仅教师可用");
    }

    public static void requireStudent(User user) {
        if (user == null || user.role() != Role.STUDENT) throw new AuthException("该操作仅学生可用");
    }

    private static void requirePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new ValidationException("口令长度至少 " + MIN_PASSWORD + " 位");
        }
    }
}
