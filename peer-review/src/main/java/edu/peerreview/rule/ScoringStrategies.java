package edu.peerreview.rule;

import edu.peerreview.ValidationException;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** 策略注册表：表驱动 —— 配置字符串 -> 策略实例。 */
public final class ScoringStrategies {

    private ScoringStrategies() {}

    private static final Map<String, Supplier<ScoringStrategy>> REGISTRY = Map.of(
            "normalized", WeightedNormalizedStrategy::new,
            "raw", RawWeightedStrategy::new);

    public static List<String> names() { return REGISTRY.keySet().stream().sorted().toList(); }

    public static ScoringStrategy of(String name) {
        if (name == null) return new WeightedNormalizedStrategy();
        Supplier<ScoringStrategy> s = REGISTRY.get(name.trim().toLowerCase());
        if (s == null) {
            throw new ValidationException("未知评分策略：" + name + "（可选：" + names() + "）");
        }
        return s.get();
    }
}
