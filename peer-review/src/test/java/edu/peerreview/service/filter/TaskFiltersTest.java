package edu.peerreview.service.filter;

import edu.peerreview.ValidationException;
import edu.peerreview.model.ReviewTask;
import edu.peerreview.model.TaskStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 表驱动过滤测试（第 4 章）。 */
class TaskFiltersTest {

    private static ReviewTask task(int id, int assignment, int submission, int reviewer, TaskStatus status, String title) {
        return new ReviewTask(id, assignment, title, false, submission, reviewer, "r", status, null);
    }

    private final List<ReviewTask> tasks = List.of(
            task(1, 10, 100, 1, TaskStatus.PENDING, "软件构造作业"),
            task(2, 10, 101, 2, TaskStatus.COMPLETED, "软件构造作业"),
            task(3, 11, 100, 1, TaskStatus.PENDING, "数据库作业"));

    @Test
    void filterByStatus() {
        List<ReviewTask> r = TaskFilters.apply(tasks, List.of("status=PENDING"));
        assertEquals(2, r.size());
        assertTrue(r.stream().allMatch(t -> t.status() == TaskStatus.PENDING));
    }

    @Test
    void filterByAssignmentAndStatus() {
        List<ReviewTask> r = TaskFilters.apply(tasks, List.of("assignment=10", "status=COMPLETED"));
        assertEquals(1, r.size());
        assertEquals(2, r.get(0).id());
    }

    @Test
    void filterByReviewerAndSubmission() {
        assertEquals(2, TaskFilters.apply(tasks, List.of("reviewer=1")).size());
        assertEquals(0, TaskFilters.apply(tasks, List.of("reviewer=1", "submission=101")).size());
        assertEquals(2, TaskFilters.apply(tasks, List.of("reviewer=1", "submission=100")).size());
    }

    @Test
    void filterByKeyword() {
        assertEquals(1, TaskFilters.apply(tasks, List.of("keyword=数据库")).size());
    }

    @Test
    void emptySpecsReturnAll() {
        assertEquals(3, TaskFilters.apply(tasks, List.of()).size());
        assertEquals(3, TaskFilters.apply(tasks, List.of("  ")).size());
    }

    @Test
    void invalidSpecsRejected() {
        assertThrows(ValidationException.class, () -> TaskFilters.parse("status"));
        assertThrows(ValidationException.class, () -> TaskFilters.parse("color=red"));
        assertThrows(ValidationException.class, () -> TaskFilters.parse("assignment=abc"));
        assertThrows(ValidationException.class, () -> TaskFilters.parse("status=DONE"));
        assertThrows(ValidationException.class, () -> TaskFilters.parse("blind=maybe"));
    }

    @Test
    void blindFilterWorks() {
        ReviewTask blind = new ReviewTask(9, 1, "t", true, 1, 1, "r", TaskStatus.PENDING, null);
        assertEquals(1, TaskFilters.apply(List.of(blind), List.of("blind=true")).size());
        assertEquals(0, TaskFilters.apply(List.of(blind), List.of("blind=false")).size());
    }
}
