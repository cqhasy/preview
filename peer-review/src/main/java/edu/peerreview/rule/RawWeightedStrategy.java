package edu.peerreview.rule;

import edu.peerreview.model.RubricItem;

import java.util.List;
import java.util.Map;

/**
 * 原始加权策略：total = Σ score_i × w_i / Σ w_i（假定各维度已经是同量纲的百分制）。
 * 用于演示：同一业务接口下可替换的不同算法。
 */
public final class RawWeightedStrategy extends AbstractScoringStrategy {

    @Override
    public String name() { return "raw"; }

    @Override
    protected double aggregate(List<RubricItem> items, Map<Integer, Double> scores) {
        double sum = 0;
        for (RubricItem item : items) sum += scores.get(item.id()) * item.weight();
        return sum / weightSum(items);
    }
}
