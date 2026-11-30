package edu.peerreview.service;

import edu.peerreview.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** 白盒测试：随机分配逻辑的边界条件（第 3/4 章）。 */
class AllocationPlanTest {

    private static Map<Integer, Integer> authors(int... pairs) {
        Map<Integer, Integer> m = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return m;
    }

    @Test
    void eachSubmissionGetsReviewers() {
        List<String> warnings = new java.util.ArrayList<>();
        Map<Integer, List<Integer>> plan = AllocationService.plan(List.of(101, 102, 103), authors(101, 1, 102, 2, 103, 3),
                List.of(1, 2, 3, 4), Map.of(), new HashMap<>(), 2, new Random(42), warnings);
        assertEquals(3, plan.size());
        plan.forEach((sub, r) -> assertEquals(2, r.size(), "提交 " + sub));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void authorNeverReviewsOwnSubmission() {
        for (int seed = 0; seed < 20; seed++) {
            Map<Integer, List<Integer>> plan = AllocationService.plan(List.of(101, 102, 103), authors(101, 1, 102, 2, 103, 3),
                    List.of(1, 2, 3, 4), Map.of(), new HashMap<>(), 2, new Random(seed), new java.util.ArrayList<>());
            plan.forEach((sub, reviewers) -> assertFalse(reviewers.contains(authors(101, 1, 102, 2, 103, 3).get(sub))));
        }
    }

    @Test
    void noDuplicateReviewerPerSubmission() {
        Map<Integer, List<Integer>> plan = AllocationService.plan(List.of(1, 2, 3, 4, 5), authors(1, 1, 2, 2, 3, 3, 4, 4, 5, 5),
                List.of(1, 2, 3, 4, 5), Map.of(), new HashMap<>(), 2, new Random(7), new java.util.ArrayList<>());
        plan.values().forEach(r -> assertEquals(r.size(), new HashSet<>(r).size()));
    }

    @Test
    void notEnoughStudentsProducesWarningAndPartialAllocation() {
        List<String> warnings = new java.util.ArrayList<>();
        // 3 名学生，每份需要 3 名评审，但最多只有 2 名可选（排除作者）
        Map<Integer, List<Integer>> plan = AllocationService.plan(List.of(1, 2, 3), authors(1, 1, 2, 2, 3, 3),
                List.of(1, 2, 3), Map.of(), new HashMap<>(), 3, new Random(1), warnings);
        assertEquals(3, plan.size());
        plan.values().forEach(r -> assertEquals(2, r.size()));
        assertTrue(warnings.stream().anyMatch(w -> w.contains("不足")));
    }

    @Test
    void existingAssignmentsAreRespectedAndToppedUp() {
        // 提交 1 已有评审人 2；需要补 1 名（不能是 1 作者、不能是 2）
        Map<Integer, Set<Integer>> existing = Map.of(1, Set.of(2));
        Map<Integer, List<Integer>> plan = AllocationService.plan(List.of(1), authors(1, 1), List.of(1, 2, 3, 4),
                existing, new HashMap<>(Map.of(2, 1)), 2, new Random(3), new java.util.ArrayList<>());
        assertEquals(1, plan.get(1).size());
        assertFalse(plan.get(1).contains(2));
        assertFalse(plan.get(1).contains(1));
    }

    @Test
    void fullyCoveredSubmissionIsSkipped() {
        Map<Integer, Set<Integer>> existing = Map.of(1, Set.of(2, 3));
        Map<Integer, List<Integer>> plan = AllocationService.plan(List.of(1), authors(1, 1), List.of(1, 2, 3, 4),
                existing, new HashMap<>(), 2, new Random(3), new java.util.ArrayList<>());
        assertTrue(plan.isEmpty());
    }

    @Test
    void loadIsBalancedAcrossReviewers() {
        // 6 名学生各提交一份，每人评 3 份 -> 每人恰好 3 个任务
        Map<Integer, Integer> authors = new HashMap<>();
        List<Integer> subs = new java.util.ArrayList<>();
        for (int i = 1; i <= 6; i++) { subs.add(100 + i); authors.put(100 + i, i); }
        Map<Integer, List<Integer>> plan = AllocationService.plan(subs, authors, List.of(1, 2, 3, 4, 5, 6),
                Map.of(), new HashMap<>(), 3, new Random(9), new java.util.ArrayList<>());
        Map<Integer, Integer> load = new HashMap<>();
        plan.values().forEach(l -> l.forEach(r -> load.merge(r, 1, Integer::sum)));
        load.forEach((r, n) -> assertEquals(3, n, "评审人 " + r));
        assertEquals(6, load.size());
    }

    @Test
    void deterministicWithSameSeed() {
        Map<Integer, Integer> authors = authors(1, 1, 2, 2, 3, 3, 4, 4);
        var a = AllocationService.plan(List.of(1, 2, 3, 4), authors, List.of(1, 2, 3, 4, 5), Map.of(), new HashMap<>(), 2, new Random(11), new java.util.ArrayList<>());
        var b = AllocationService.plan(List.of(1, 2, 3, 4), authors, List.of(1, 2, 3, 4, 5), Map.of(), new HashMap<>(), 2, new Random(11), new java.util.ArrayList<>());
        assertEquals(a, b);
    }

    @Test
    void zeroReviewersRejected() {
        assertThrows(ValidationException.class, () -> AllocationService.plan(List.of(1), authors(1, 1), List.of(1, 2),
                Map.of(), new HashMap<>(), 0, new Random(), new java.util.ArrayList<>()));
    }

    @Test
    void authorNotInStudentListStillAllocates() {
        // 作者（例如教师测试账号）不在选课学生中，仍可为该提交分配全部学生
        Map<Integer, List<Integer>> plan = AllocationService.plan(List.of(1), authors(1, 99), List.of(1, 2, 3),
                Map.of(), new HashMap<>(), 3, new Random(1), new java.util.ArrayList<>());
        assertEquals(3, plan.get(1).size());
    }
}
