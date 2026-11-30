package edu.peerreview.service;

import edu.peerreview.ValidationException;
import edu.peerreview.model.Assignment;
import edu.peerreview.model.ReviewRecord;
import edu.peerreview.model.RubricItem;
import edu.peerreview.model.Submission;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 业务层纯函数测试：统计计算、评分细则校验、提交内容校验。 */
class ServiceLogicTest {

    private final List<RubricItem> rubric = List.of(
            new RubricItem(1, 1, 1, "完整性", "", 40, 0, 100),
            new RubricItem(2, 1, 2, "规范性", "", 60, 0, 100));
    private final Assignment assignment = new Assignment(1, 1, "软件构造", "作业", "", false, 2, null, null, null, null, rubric);
    private final Submission submission = new Submission(10, 1, "作业", 3, "张三", "内容", null, null);

    private static ReviewRecord record(int id, double total, Map<Integer, Double> scores) {
        return new ReviewRecord(id, id, 10, 2, "评审", total, "评语" + id, scores, null);
    }

    @Test
    void statsWithNoReviewsAreNull() {
        StatsService.SubmissionStats s = StatsService.statOf(assignment, submission, List.of());
        assertEquals(0, s.reviewerCount());
        assertNull(s.avg());
        assertNull(s.max());
        assertNull(s.min());
    }

    @Test
    void statsWithSingleReview() {
        StatsService.SubmissionStats s = StatsService.statOf(assignment, submission,
                List.of(record(1, 80.0, Map.of(1, 80.0, 2, 80.0))));
        assertEquals(1, s.reviewerCount());
        assertEquals(80.0, s.avg());
        assertEquals(80.0, s.max());
        assertEquals(80.0, s.min());
    }

    @Test
    void statsAverageMaxMinAndRubricAverages() {
        List<ReviewRecord> rs = List.of(
                record(1, 70.0, Map.of(1, 60.0, 2, 76.67)),
                record(2, 90.0, Map.of(1, 100.0, 2, 83.33)),
                record(3, 80.0, Map.of(1, 80.0, 2, 80.0)));
        StatsService.SubmissionStats s = StatsService.statOf(assignment, submission, rs);
        assertEquals(3, s.reviewerCount());
        assertEquals(80.0, s.avg());
        assertEquals(90.0, s.max());
        assertEquals(70.0, s.min());
        // (60+100+80)/3 = 80 ; (76.67+83.33+80)/3 = 80
        assertEquals(80.0, s.avgByRubric().get(1));
        assertEquals(80.0, s.avgByRubric().get(2), 0.01);
        assertEquals(List.of("评语1", "评语2", "评语3"), s.comments());
    }

    @Test
    void statsRoundsToTwoDecimals() {
        StatsService.SubmissionStats s = StatsService.statOf(assignment, submission,
                List.of(record(1, 70.0, Map.of(1, 70.0)), record(2, 80.0, Map.of(1, 80.0)), record(3, 80.0, Map.of(1, 80.0))));
        assertEquals(76.67, s.avg());
    }

    @Test
    void rubricValidation() {
        assertThrows(ValidationException.class, () -> AssignmentService.validateRubric(List.of()));
        assertThrows(ValidationException.class, () -> AssignmentService.validateRubric(List.of(new RubricItem(0, 0, 1, " ", "", 10, 0, 10))));
        assertThrows(ValidationException.class, () -> AssignmentService.validateRubric(List.of(new RubricItem(0, 0, 1, "a", "", 0, 0, 10))));
        assertThrows(ValidationException.class, () -> AssignmentService.validateRubric(List.of(new RubricItem(0, 0, 1, "a", "", 10, 10, 0))));
        assertDoesNotThrow(() -> AssignmentService.validateRubric(rubric));
    }

    @Test
    void rubricNormalizeResetsIdsAndResequences() {
        List<RubricItem> in = List.of(new RubricItem(9, 7, 5, " 完整性 ", " x ", 40, 0, 100),
                new RubricItem(8, 7, 2, "规范性", null, 60, 0, 100));
        List<RubricItem> out = AssignmentService.normalizeRubric(in);
        assertEquals(0, out.get(0).id());
        assertEquals(1, out.get(0).seq());
        assertEquals("完整性", out.get(0).name());
        assertEquals(2, out.get(1).seq());
        assertEquals("", out.get(1).description());
    }

    @Test
    void submissionContentValidation() {
        assertThrows(ValidationException.class, () -> SubmissionService.validateContent("   "));
        assertThrows(ValidationException.class, () -> SubmissionService.validateContent(null));
        assertThrows(ValidationException.class, () -> SubmissionService.validateContent("x".repeat(20001)));
        assertEquals("ok", SubmissionService.validateContent("  ok  "));
    }
}
