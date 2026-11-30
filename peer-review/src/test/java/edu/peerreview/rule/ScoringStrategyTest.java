package edu.peerreview.rule;

import edu.peerreview.ValidationException;
import edu.peerreview.model.RubricItem;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 白盒测试：加权分数计算及其边界条件（第 4 章）。 */
class ScoringStrategyTest {

    private static RubricItem item(int id, double w, double min, double max) {
        return new RubricItem(id, 1, id, "维度" + id, "", w, min, max);
    }

    private final List<RubricItem> rubric = List.of(item(1, 40, 0, 100), item(2, 30, 0, 100), item(3, 30, 0, 100));
    private final ScoringStrategy normalized = new WeightedNormalizedStrategy();
    private final ScoringStrategy raw = new RawWeightedStrategy();

    @Test
    void normalizedAllMaxIsHundred() {
        assertEquals(100.0, normalized.compute(rubric, Map.of(1, 100.0, 2, 100.0, 3, 100.0)), 1e-9);
    }

    @Test
    void normalizedAllMinIsZero() {
        assertEquals(0.0, normalized.compute(rubric, Map.of(1, 0.0, 2, 0.0, 3, 0.0)), 1e-9);
    }

    @Test
    void weightedAverageMatchesHandCalculation() {
        // (80*40 + 60*30 + 90*30) / 100 = 77
        assertEquals(77.0, normalized.compute(rubric, Map.of(1, 80.0, 2, 60.0, 3, 90.0)), 1e-9);
    }

    @Test
    void normalizedHandlesDifferentScoreRanges() {
        // 维度1 区间 0~5，得分 4 -> 80；维度2 区间 0~100，得分 50；等权重 -> 65
        List<RubricItem> items = List.of(item(1, 50, 0, 5), item(2, 50, 0, 100));
        assertEquals(65.0, normalized.compute(items, Map.of(1, 4.0, 2, 50.0)), 1e-9);
    }

    @Test
    void rawStrategyDiffersWhenRangesDiffer() {
        List<RubricItem> items = List.of(item(1, 50, 0, 5), item(2, 50, 0, 100));
        // raw: (4*50 + 50*50) / 100 = 27
        assertEquals(27.0, raw.compute(items, Map.of(1, 4.0, 2, 50.0)), 1e-9);
    }

    @Test
    void weightsAreProportionalNotRequiredToSumHundred() {
        // 权重 1:3 等价于 25:75
        List<RubricItem> items = List.of(item(1, 1, 0, 100), item(2, 3, 0, 100));
        assertEquals(55.0, normalized.compute(items, Map.of(1, 100.0, 2, 40.0)), 1e-9);
    }

    @Test
    void resultIsRoundedToTwoDecimals() {
        // (1*40 + 0*60)/100 = 0.4 ; 使用 1/3 权重制造循环小数
        List<RubricItem> items = List.of(item(1, 1, 0, 3), item(2, 1, 0, 3), item(3, 1, 0, 3));
        double r = normalized.compute(items, Map.of(1, 1.0, 2, 1.0, 3, 1.0));
        assertEquals(33.33, r, 1e-9);
    }

    @Test
    void missingScoreRejected() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> normalized.compute(rubric, Map.of(1, 80.0, 2, 60.0)));
        assertTrue(ex.getMessage().contains("维度3"));
    }

    @Test
    void scoreBelowMinRejected() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> normalized.compute(rubric, Map.of(1, -1.0, 2, 60.0, 3, 90.0)));
        assertTrue(ex.getMessage().contains("超出区间"));
    }

    @Test
    void scoreAboveMaxRejected() {
        assertThrows(ValidationException.class,
                () -> normalized.compute(rubric, Map.of(1, 80.0, 2, 101.0, 3, 90.0)));
    }

    @Test
    void boundaryScoresAreInclusive() {
        assertDoesNotThrow(() -> normalized.compute(rubric, Map.of(1, 0.0, 2, 100.0, 3, 50.0)));
    }

    @Test
    void nonPositiveWeightRejected() {
        List<RubricItem> items = List.of(item(1, 0, 0, 100));
        assertThrows(ValidationException.class, () -> normalized.compute(items, Map.of(1, 50.0)));
    }

    @Test
    void invalidRangeRejected() {
        List<RubricItem> items = List.of(item(1, 10, 100, 0));
        assertThrows(ValidationException.class, () -> normalized.compute(items, Map.of(1, 50.0)));
    }

    @Test
    void emptyRubricRejected() {
        assertThrows(ValidationException.class, () -> normalized.compute(List.of(), Map.of()));
    }

    @Test
    void nanScoreRejected() {
        assertThrows(ValidationException.class,
                () -> normalized.compute(rubric, Map.of(1, 80.0, 2, 60.0, 3, Double.NaN)));
    }

    @Test
    void registryResolvesByNameAndRejectsUnknown() {
        assertEquals("normalized", ScoringStrategies.of("normalized").name());
        assertEquals("raw", ScoringStrategies.of(" RAW ").name());
        assertEquals("normalized", ScoringStrategies.of(null).name());
        assertThrows(ValidationException.class, () -> ScoringStrategies.of("magic"));
    }
}
