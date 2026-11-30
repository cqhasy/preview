package edu.peerreview.rule;

import edu.peerreview.model.RubricItem;

import java.util.List;
import java.util.Map;

/**
 * 归一化加权策略（默认）：
 * 每个维度先线性归一化到 0~100：norm = (score - min) / (max - min) * 100，
 * 再按权重加权：total = Σ norm_i × w_i / Σ w_i。
 * 好处：不同维度可以使用不同分值区间（如 0~5 与 0~100），最终总分统一为百分制。
 */
public final class WeightedNormalizedStrategy extends AbstractScoringStrategy {

    @Override
    public String name() { return "normalized"; }

    @Override
    protected double aggregate(List<RubricItem> items, Map<Integer, Double> scores) {
        double sum = 0;
        for (RubricItem item : items) {
            double norm = (scores.get(item.id()) - item.minScore()) / item.range() * 100.0;
            sum += norm * item.weight();
        }
        return sum / weightSum(items);
    }
}
