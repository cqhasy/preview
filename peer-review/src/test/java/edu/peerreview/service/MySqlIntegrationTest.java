package edu.peerreview.service;

import edu.peerreview.dao.ConnectionManager;
import edu.peerreview.dao.DbInitializer;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.TaskStatus;
import edu.peerreview.model.User;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 真实 MySQL 集成测试（默认跳过）。设置 JVM 参数后启用：
 * <pre>
 * mvn -Dpr.mysql.url="jdbc:mysql://127.0.0.1:3307/peer_review_it?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai" \
 *     -Dpr.mysql.user=root -Dpr.mysql.password= -Dtest=MySqlIntegrationTest test
 * </pre>
 * 流程：删除并重建数据库 -> 建表 + 示例数据 -> 登录 -> 分配 -> 盲评打分 -> 统计导出 -> 正则检索 -> 再次初始化幂等。
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MySqlIntegrationTest {

    static final String URL = System.getProperty("pr.mysql.url");
    static final String USER = System.getProperty("pr.mysql.user", "root");
    static final String PASSWORD = System.getProperty("pr.mysql.password", "");
    static Services svc;

    @TempDir
    Path tmp;

    @BeforeAll
    static void connect() throws Exception {
        Assumptions.assumeTrue(URL != null && !URL.isBlank(), "未设置 -Dpr.mysql.url，跳过 MySQL 集成测试");
        ConnectionManager.configure(URL, USER, PASSWORD, "com.mysql.cj.jdbc.Driver");
        ConnectionManager cm = ConnectionManager.getInstance();
        String db = cm.databaseName();
        assertNotNull(db);
        try (Statement st = cm.openServerConnection().createStatement()) {
            st.execute("DROP DATABASE IF EXISTS " + db);
        }
        svc = Services.get();
    }

    @Test
    @Order(1)
    void schemaAndSeedCreatedOnMySql() {
        String report = DbInitializer.init(true);
        assertTrue(report.contains("示例数据"), report);
        assertEquals(7, svc.userDao.findAll().size());
        assertEquals(4, svc.submissionDao.findByAssignment(1).size());
        assertEquals(3, svc.assignments.get(1).rubricItems().size());
        // 幂等：再次初始化不应报错，也不应重复导入示例数据
        String again = DbInitializer.init(true);
        assertFalse(again.contains("示例数据"));
        assertEquals(7, svc.userDao.findAll().size());
    }

    @Test
    @Order(2)
    void fullFlowOnMySql() throws Exception {
        User teacher = svc.auth.login("teacher", "123456");
        User reviewer = svc.auth.login("s06", "123456");

        var result = svc.allocation.allocate(teacher, 1);
        assertEquals(8, result.created());
        List<ReviewTask> tasks = svc.reviewTaskDao.findByAssignment(1);
        assertEquals(8, tasks.size());
        assertTrue(tasks.stream().allMatch(t -> t.status() == TaskStatus.PENDING));

        ReviewTask mine = svc.reviews.tasksFor(reviewer, List.of("status=PENDING")).get(0);
        var item = svc.reviews.open(reviewer, mine.id());
        assertTrue(item.isBlind());
        assertEquals("匿名学生", item.authorLabel());
        Map<Integer, Double> scores = new LinkedHashMap<>();
        item.assignment().rubricItems().forEach(r -> scores.put(r.id(), 85.0));
        var saved = svc.reviews.submit(reviewer, mine.id(), scores, "MySQL 上完成的评审：结构完整，建议补充测试说明。");
        assertEquals(85.0, saved.totalScore(), 1e-9);
        assertEquals(TaskStatus.COMPLETED, svc.reviewTaskDao.findById(mine.id()).orElseThrow().status());

        var stats = svc.stats.summarize(teacher, 1);
        assertEquals(1, stats.stream().filter(s -> s.reviewerCount() > 0).count());
        Path csv = svc.stats.exportCsv(teacher, 1, tmp);
        assertTrue(Files.readString(csv).contains("85.00"));

        assertEquals(1, svc.search.searchReviews(teacher, "MySQL", new SearchService.Scope(1, 1)).size());
        assertTrue(svc.logDao.findRecent(50).stream().anyMatch(l -> "REVIEW_SUBMIT".equals(l.action())));
    }

    @Test
    @Order(3)
    void timestampsAndDecimalsRoundTrip() {
        // DATETIME / DECIMAL / TINYINT 在 MySQL 上的往返
        var s = svc.submissionDao.findByAssignment(1).get(0);
        assertNotNull(s.submittedAt());
        assertTrue(s.submittedAt().isBefore(LocalDateTime.now()));
        var a = svc.assignments.get(1);
        assertEquals(40.0, a.rubricItems().get(0).weight());
        assertTrue(a.blindReview());
    }
}
