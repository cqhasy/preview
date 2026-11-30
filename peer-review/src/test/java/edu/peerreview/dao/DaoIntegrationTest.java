package edu.peerreview.dao;

import edu.peerreview.ConflictException;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.ReviewRecord;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.Role;
import edu.peerreview.model.TaskStatus;
import edu.peerreview.model.User;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** DAO 集成测试：在 H2（MySQL 兼容模式）上执行真实 SQL，验证 CRUD、约束与事务回滚。 */
class DaoIntegrationTest {

    @BeforeAll
    static void initDatabase() throws Exception {
        ConnectionManager.configure("jdbc:h2:mem:dao_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
                "sa", "", "org.h2.Driver");
        String report = DbInitializer.init(true);
        assertTrue(report.contains("示例数据"));
    }

    @Test
    void schemaScriptSplitsCorrectly() throws Exception {
        List<String> stmts;
        try (var in = DaoIntegrationTest.class.getResourceAsStream("/db/schema.sql")) {
            stmts = DbInitializer.split(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        assertTrue(stmts.size() >= 10);
        assertTrue(stmts.stream().noneMatch(s -> s.toUpperCase().startsWith("CREATE DATABASE")));
        assertTrue(stmts.stream().noneMatch(s -> s.toUpperCase().startsWith("USE ")));
        assertTrue(stmts.stream().anyMatch(s -> s.contains("CREATE TABLE IF NOT EXISTS users")));
    }

    @Test
    void userCrudRoundTrip() {
        UserDao dao = new UserDao();
        User u = dao.insert(new User(0, "stu_x", "hash", "测试学生", Role.STUDENT, "S001", null));
        assertTrue(u.id() > 0);
        User loaded = dao.findById(u.id()).orElseThrow();
        assertEquals("stu_x", loaded.username());
        assertEquals(Role.STUDENT, loaded.role());
        assertNotNull(loaded.createdAt());
        dao.updateProfile(u.id(), "改名", "S002");
        assertEquals("改名", dao.findByUsername("stu_x").orElseThrow().displayName());
        dao.updatePassword(u.id(), "newhash");
        assertEquals("newhash", dao.findById(u.id()).orElseThrow().passwordHash());
        dao.delete(u.id());
        assertTrue(dao.findById(u.id()).isEmpty());
    }

    @Test
    void duplicateUsernameIsConflict() {
        UserDao dao = new UserDao();
        assertThrows(ConflictException.class, () -> dao.insert(new User(0, "s01", "h", "重复", Role.STUDENT, null, null)));
    }

    @Test
    void seedDataLoaded() {
        UserDao users = new UserDao();
        assertEquals(1, users.findByRole(Role.TEACHER).size());
        assertTrue(users.findByRole(Role.STUDENT).size() >= 6);
        CourseDao courses = new CourseDao();
        var course = courses.findByTeacher(1).get(0);
        assertEquals("软件构造", course.name());
        assertEquals(6, course.studentCount());
        assertEquals(6, users.findStudentsByCourse(course.id()).size());
    }

    @Test
    void courseEnrollmentRoundTrip() {
        CourseDao dao = new CourseDao();
        User t = new UserDao().findByUsername("teacher").orElseThrow();
        var c = dao.insert(new edu.peerreview.model.Course(0, "T" + System.nanoTime() % 100000, "临时课程", t.id(), "", "2026", "d", null, 0));
        assertTrue(c.id() > 0);
        dao.setStudents(c.id(), List.of(2, 3));
        assertEquals(List.of(2, 3), dao.findStudentIds(c.id()));
        assertEquals(2, dao.findById(c.id()).orElseThrow().studentCount());
        dao.delete(c.id());
        assertTrue(dao.findById(c.id()).isEmpty());
    }

    @Test
    void assignmentWithRubricRoundTrip() {
        AssignmentDao dao = new AssignmentDao();
        Assignment a = dao.findById(1).orElseThrow();
        assertEquals(3, a.rubricItems().size());
        assertEquals("完整性", a.rubricItems().get(0).name());
        assertEquals(40.0, a.rubricItems().get(0).weight());
        assertTrue(a.blindReview());
        assertEquals(2, a.reviewsPerSubmission());
        assertNotNull(a.reviewDeadline());
        assertEquals(1, dao.findByCourse(1).size());
        assertEquals(1, dao.findByStudent(2).size());
        assertTrue(dao.findByStudent(999).isEmpty());
    }

    @Test
    void submissionsAndTasksAndRecords() {
        SubmissionDao subDao = new SubmissionDao();
        ReviewTaskDao taskDao = new ReviewTaskDao();
        ReviewRecordDao recDao = new ReviewRecordDao();
        AssignmentDao asgDao = new AssignmentDao();

        var subs = subDao.findByAssignment(1);
        assertEquals(4, subs.size());
        var s = subs.get(0);
        assertEquals("陈一", s.studentName());
        assertEquals("课程设计：AI 辅助同伴互评工具", s.assignmentTitle());
        assertTrue(subDao.findByAssignmentAndStudent(1, s.studentId()).isPresent());
        assertEquals(4, subDao.findByCourse(1).size());
        assertEquals(1, subDao.findByStudent(s.studentId()).size());

        int rubricId = asgDao.findById(1).orElseThrow().rubricItems().get(0).id();
        var created = taskDao.insertBatch(List.of(new ReviewTask(0, 1, "t", true, s.id(), 6, "", TaskStatus.PENDING, LocalDateTime.now())));
        assertEquals(1, created.size());
        int taskId = created.get(0).id();
        assertTrue(taskDao.exists(s.id(), 6));
        assertFalse(taskDao.exists(s.id(), 7));
        assertEquals(1, taskDao.findByAssignment(1).size());
        assertEquals(1, taskDao.findByReviewer(6).size());

        recDao.insert(new ReviewRecord(0, taskId, s.id(), 6, "赵五", 88.5, "很好的作业", Map.of(rubricId, 90.0), LocalDateTime.now()));
        var loaded = recDao.findByTask(taskId).orElseThrow();
        assertEquals(88.5, loaded.totalScore());
        assertEquals(90.0, loaded.scoresByRubricItemId().get(rubricId));
        assertEquals(TaskStatus.COMPLETED, taskDao.findById(taskId).orElseThrow().status());
        assertFalse(recDao.findBySubmission(s.id()).isEmpty());
        assertFalse(recDao.findByReviewer(6).isEmpty());
        assertFalse(recDao.findByAssignment(1).isEmpty());

        // 唯一约束：同一评审人重复评审同一作业
        assertThrows(ConflictException.class, () -> taskDao.insertBatch(List.of(
                new ReviewTask(0, 1, "t", true, s.id(), 6, "", TaskStatus.PENDING, LocalDateTime.now()))));
    }

    @Test
    void transactionRollsBackOnFailure() {
        assertThrows(RuntimeException.class, () -> ConnectionManager.getInstance().inTransaction(c -> {
            try (var ps = c.prepareStatement("INSERT INTO users(username, password_hash, display_name, role) VALUES ('tx_user','h','TX','STUDENT')")) {
                ps.executeUpdate();
            }
            throw new SQLException("boom", "23000");
        }));
        assertTrue(new UserDao().findByUsername("tx_user").isEmpty());
    }

    @Test
    void pingSucceeds() {
        assertNull(ConnectionManager.getInstance().ping());
    }
}
