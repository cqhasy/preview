package edu.peerreview.service;

import edu.peerreview.AppException;
import edu.peerreview.AuthException;
import edu.peerreview.ConflictException;
import edu.peerreview.NotFoundException;
import edu.peerreview.ValidationException;
import edu.peerreview.dao.ConnectionManager;
import edu.peerreview.dao.DbInitializer;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.ReviewRecord;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.Role;
import edu.peerreview.model.Submission;
import edu.peerreview.model.TaskStatus;
import edu.peerreview.model.User;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 端到端业务流程集成测试（第 5 章）：登录 -> 提交 -> 分配 -> 盲评打分 -> 冲突检测 -> 统计导出 -> 正则检索。
 * 运行在 H2（MySQL 兼容模式）上，表结构与示例数据与生产一致。
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FlowIntegrationTest {

    @TempDir
    Path tmp;

    static Services svc;

    @BeforeAll
    static void initDatabase() {
        ConnectionManager.configure("jdbc:h2:mem:flow_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
                "sa", "", "org.h2.Driver");
        DbInitializer.init(true);
        svc = Services.get();
    }

    private User teacher() { return svc.auth.login("teacher", "123456"); }
    private User student(String name) { return svc.auth.login(name, "123456"); }

    /** 选一份该评审人尚未被分配、且不是自己写的提交。 */
    private Submission freeTarget(int reviewerId) {
        return svc.submissionDao.findByAssignment(1).stream()
                .filter(s -> s.studentId() != reviewerId && !svc.reviewTaskDao.exists(s.id(), reviewerId))
                .findFirst().orElseThrow();
    }

    @Test
    @Order(1)
    void loginRejectsWrongPasswordAndUnknownUser() {
        assertThrows(AuthException.class, () -> svc.auth.login("s01", "wrong"));
        assertThrows(AuthException.class, () -> svc.auth.login("nobody", "123456"));
        assertThrows(ValidationException.class, () -> svc.auth.login("", ""));
    }

    @Test
    @Order(2)
    void studentCannotUseTeacherFunctions() {
        User s = student("s01");
        assertThrows(AuthException.class, () -> svc.courses.listForTeacher(s));
        assertThrows(AuthException.class, () -> svc.allocation.allocate(s, 1));
        assertThrows(AuthException.class, () -> svc.submissions.listForAssignment(s, 1));
    }

    @Test
    @Order(3)
    void unenrolledStudentCannotSubmit() {
        User teacher = teacher();
        User outsider = svc.auth.addStudent(teacher, "outsider_" + (System.nanoTime() % 100000), "123456", "旁听生", null);
        assertThrows(AuthException.class, () -> svc.submissions.submit(outsider, 1, "内容", null));
    }

    @Test
    @Order(4)
    void emptySubmissionRejectedAndDuplicateRejected() {
        User s = student("s01");
        assertThrows(ValidationException.class, () -> svc.submissions.submit(s, 1, "   ", null));
        assertThrows(ConflictException.class, () -> svc.submissions.submit(s, 1, "再次提交", null));
        // 更新允许
        var before = svc.submissionDao.findByAssignmentAndStudent(1, s.id()).orElseThrow();
        var updated = svc.submissions.update(s, before.id(), before.content() + "\n补充：测试通过。", null);
        assertTrue(updated.content().contains("补充"));
    }

    @Test
    @Order(5)
    void allocationCoversEverySubmissionWithoutSelfOrDuplicateReview() {
        User teacher = teacher();
        var result = svc.allocation.allocate(teacher, 1);
        assertEquals(2, result.reviewsPerSubmission());
        assertEquals(4, result.coverage().size());
        result.coverage().forEach((sub, n) -> assertEquals(2, (int) n));
        assertFalse(result.hasWarnings());

        var authorOf = new java.util.HashMap<Integer, Integer>();
        svc.submissionDao.findByAssignment(1).forEach(s -> authorOf.put(s.id(), s.studentId()));
        for (ReviewTask t : svc.reviewTaskDao.findByAssignment(1)) {
            assertNotEquals(authorOf.get(t.submissionId()), t.reviewerId(), "评审人不能是作者");
            assertEquals(TaskStatus.PENDING, t.status());
        }
        // 重复执行只补齐：不应新增
        var again = svc.allocation.allocate(teacher, 1);
        assertEquals(0, again.created());
    }

    @Test
    @Order(6)
    void blindReviewMasksAuthorAndReviewFlowCompletesTask() {
        // 使用一个尚无任务的评审人：s06
        User reviewer = student("s06");
        var target = freeTarget(reviewer.id());
        var task = svc.reviewTaskDao.insertBatch(List.of(new ReviewTask(0, 1, "t", true, target.id(), reviewer.id(), "",
                TaskStatus.PENDING, LocalDateTime.now()))).get(0);

        var item = svc.reviews.open(reviewer, task.id());
        assertTrue(item.isBlind());
        assertEquals(AllocationService.ANONYMOUS_LABEL, item.authorLabel());
        assertEquals(0, item.submission().studentId());
        assertEquals(target.content(), item.submission().content());
        assertFalse(item.isCompleted());

        // 缺少维度得分 / 评语为空 -> 拒绝
        Map<Integer, Double> partial = new LinkedHashMap<>();
        partial.put(item.assignment().rubricItems().get(0).id(), 80.0);
        assertThrows(ValidationException.class, () -> svc.reviews.submit(reviewer, task.id(), partial, "评语"));
        Map<Integer, Double> full = new LinkedHashMap<>();
        item.assignment().rubricItems().forEach(r -> full.put(r.id(), 80.0));
        assertThrows(ValidationException.class, () -> svc.reviews.submit(reviewer, task.id(), full, "  "));

        ReviewRecord saved = svc.reviews.submit(reviewer, task.id(), full, "结构清晰，测试充分，建议补充 UML 类图。");
        assertEquals(80.0, saved.totalScore(), 1e-9);
        assertEquals(TaskStatus.COMPLETED, svc.reviewTaskDao.findById(task.id()).orElseThrow().status());

        // 重复提交 -> 冲突
        assertThrows(ConflictException.class, () -> svc.reviews.submit(reviewer, task.id(), full, "再评一次"));
        // 打开后为只读
        var done = svc.reviews.open(reviewer, task.id());
        assertTrue(done.isCompleted());
        assertEquals("结构清晰，测试充分，建议补充 UML 类图。", done.existing().comment());

        // 他人不能打开该任务；教师可以
        assertThrows(AuthException.class, () -> svc.reviews.open(student("s05"), task.id()));
        assertTrue(svc.reviews.open(teacher(), task.id()).isCompleted());
    }

    @Test
    @Order(7)
    void selfReviewRejected() {
        User s = student("s03");
        var own = svc.submissionDao.findByAssignmentAndStudent(1, s.id()).orElseThrow();
        var task = svc.reviewTaskDao.insertBatch(List.of(new ReviewTask(0, 1, "t", true, own.id(), s.id(), "",
                TaskStatus.PENDING, LocalDateTime.now()))).get(0);
        assertThrows(ConflictException.class, () -> svc.reviews.open(s, task.id()));
    }

    @Test
    @Order(8)
    void taskListFiltersByStatus() {
        User reviewer = student("s06");
        var all = svc.reviews.tasksFor(reviewer, List.of());
        var pending = svc.reviews.tasksFor(reviewer, List.of("status=PENDING"));
        var completed = svc.reviews.tasksFor(reviewer, List.of("status=COMPLETED"));
        assertEquals(all.size(), pending.size() + completed.size());
        assertTrue(completed.stream().allMatch(t -> t.status() == TaskStatus.COMPLETED));
        assertThrows(ValidationException.class, () -> svc.reviews.tasksFor(reviewer, List.of("status=XX")));
    }

    @Test
    @Order(9)
    void statsAndCsvExport() throws Exception {
        User teacher = teacher();
        var stats = svc.stats.summarize(teacher, 1);
        assertEquals(4, stats.size());
        var reviewed = stats.stream().filter(s -> s.reviewerCount() > 0).toList();
        assertEquals(1, reviewed.size());
        assertEquals(80.0, reviewed.get(0).avg());
        assertEquals(80.0, reviewed.get(0).max());
        assertEquals(80.0, reviewed.get(0).min());
        assertTrue(stats.stream().anyMatch(s -> s.reviewerCount() == 0));

        Path file = svc.stats.exportCsv(teacher, 1, tmp);
        assertTrue(Files.exists(file));
        String csv = Files.readString(file);
        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("课程"));
        assertTrue(csv.contains("完整性平均"));
        assertTrue(csv.contains("结构清晰，测试充分"));
        assertTrue(csv.contains(reviewed.get(0).submission().studentName()));
    }

    @Test
    @Order(10)
    void regexSearchSubmissionsAndComments() {
        User teacher = teacher();
        var subs = svc.search.searchSubmissions(teacher, "策略模式", new SearchService.Scope(1, null));
        assertEquals(2, subs.size()); // s02 与 s03 的作业文本都提到“策略模式”
        assertEquals("李二", subs.get(0).studentName());
        var all = svc.search.searchSubmissions(teacher, "设计|测试", new SearchService.Scope(null, null));
        assertTrue(all.size() >= 2);
        var hits = svc.search.searchReviews(teacher, "UML", new SearchService.Scope(1, 1));
        assertEquals(1, hits.size());
        assertThrows(ValidationException.class, () -> svc.search.searchSubmissions(teacher, "(", new SearchService.Scope(1, 1)));
    }

    @Test
    @Order(11)
    void assignmentLifecycleValidation() {
        User teacher = teacher();
        Assignment a = svc.assignments.get(1);
        // 已有提交 -> 不能删除
        assertThrows(ConflictException.class, () -> svc.assignments.delete(teacher, 1));
        // 已有互评 -> 不能修改评分细则，但可改描述
        Assignment changedRubric = new Assignment(1, 1, "", a.title(), a.description(), true, 2, a.reviewOpenTime(), a.reviewDeadline(),
                null, null, List.of(new edu.peerreview.model.RubricItem(0, 0, 1, "完整性", "", 50, 0, 100),
                new edu.peerreview.model.RubricItem(0, 0, 2, "规范性", "", 30, 0, 100),
                new edu.peerreview.model.RubricItem(0, 0, 3, "创新性", "", 30, 0, 100)));
        assertThrows(ConflictException.class, () -> svc.assignments.save(teacher, changedRubric));
        Assignment sameRubric = new Assignment(1, 1, "", a.title(), "新描述", true, 2, a.reviewOpenTime(), a.reviewDeadline(),
                null, null, a.rubricItems());
        Assignment saved = svc.assignments.save(teacher, sameRubric);
        assertEquals("新描述", saved.description());
        assertEquals(3, saved.rubricItems().size());
        assertEquals(a.rubricItems().get(0).id(), saved.rubricItems().get(0).id(), "已有互评时评分细则 id 不应改变");
        // 匿名开关
        assertFalse(svc.assignments.setBlindReview(teacher, 1, false).blindReview());
        svc.assignments.setBlindReview(teacher, 1, true);
        // 非法时间
        Assignment bad = new Assignment(0, 1, "", "新作业", "", false, 2, LocalDateTime.of(2026, 12, 31, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0),
                null, null, a.rubricItems());
        assertThrows(ValidationException.class, () -> svc.assignments.save(teacher, bad));
    }

    @Test
    @Order(12)
    void reviewOutsideWindowRejected() {
        User teacher = teacher();
        User reviewer = student("s04");
        Assignment a = svc.assignments.get(1);
        var target = freeTarget(reviewer.id());
        var task = svc.reviewTaskDao.insertBatch(List.of(new ReviewTask(0, 1, "t", true, target.id(), reviewer.id(), "",
                TaskStatus.PENDING, LocalDateTime.now()))).get(0);

        // 截止时间改为昨天 -> 不在窗口内
        Assignment closed = new Assignment(1, 1, "", a.title(), a.description(), true, 2, a.reviewOpenTime(), LocalDateTime.now().minusDays(1),
                null, null, a.rubricItems());
        svc.assignments.save(teacher, closed);
        Map<Integer, Double> scores = new LinkedHashMap<>();
        svc.assignments.get(1).rubricItems().forEach(r -> scores.put(r.id(), 90.0));
        ValidationException ex = assertThrows(ValidationException.class, () -> svc.reviews.submit(reviewer, task.id(), scores, "好"));
        assertTrue(ex.getMessage().contains("时间窗口"));

        // 恢复窗口后可提交
        Assignment open = new Assignment(1, 1, "", a.title(), a.description(), true, 2, a.reviewOpenTime(), LocalDateTime.now().plusDays(30),
                null, null, a.rubricItems());
        svc.assignments.save(teacher, open);
        assertEquals(90.0, svc.reviews.submit(reviewer, task.id(), scores, "好").totalScore(), 1e-9);
    }

    @Test
    @Order(13)
    void courseLifecycle() {
        User teacher = teacher();
        var course = svc.courses.save(teacher, new edu.peerreview.model.Course(0, "CS9" + (System.nanoTime() % 1000), "新课程", teacher.id(), "", "2026", "", null, 0));
        assertTrue(course.id() > 0);
        svc.courses.setStudents(teacher, course.id(), List.of(2, 3));
        assertEquals(2, svc.courses.get(course.id()).studentCount());
        assertEquals(2, svc.courses.listForStudent(2).size());
        assertThrows(ValidationException.class, () -> svc.courses.setStudents(teacher, course.id(), List.of(1)));
        assertThrows(NotFoundException.class, () -> svc.courses.get(99999));
        // 其他教师不能操作
        User other = new UserDaoHelper().createTeacher("t_" + (System.nanoTime() % 100000));
        assertThrows(AuthException.class, () -> svc.courses.delete(other, course.id()));
        svc.courses.delete(teacher, course.id());
        assertThrows(NotFoundException.class, () -> svc.courses.get(course.id()));
    }

    @Test
    @Order(14)
    void operationLogRecorded() {
        teacher(); // 登录会写日志
        var logs = svc.logDao.findRecent(200);
        assertTrue(logs.stream().anyMatch(l -> "LOGIN".equals(l.action())));
        assertTrue(logs.stream().anyMatch(l -> "REVIEW_SUBMIT".equals(l.action())));
    }

    @Test
    @Order(15)
    void genericAppExceptionIsCatchableByGui() {
        assertThrows(AppException.class, () -> svc.reviews.open(student("s01"), 999999));
    }

    /** 直接通过 DAO 创建另一位教师（AuthService 只允许新增学生）。 */
    private final class UserDaoHelper {
        User createTeacher(String name) {
            return svc.userDao.insert(new User(0, name, edu.peerreview.util.FileUtil.sha256("123456"), "另一教师", Role.TEACHER, null, null));
        }
    }
}
