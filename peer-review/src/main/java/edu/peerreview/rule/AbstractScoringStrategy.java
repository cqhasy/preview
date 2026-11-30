package edu.peerreview.rule;

import edu.peerreview.ValidationException;
import edu.peerreview.model.RubricItem;

import java.util.List;
import java.util.Map;

/** 策略公共校验逻辑（模板方法的思想：校验放抽象类，算法留给子类）。 */
abstract class AbstractScoringStrategy implements ScoringStrategy {

    @Override
    public double compute(List<RubricItem> items, Map<Integer, Double> scores) {
        if (items == null || items.isEmpty()) {
            throw new ValidationException("作业没有评分细则，无法计算分数");
        }
        double weightSum = 0;
        for (RubricItem item : items) {
            Double s = scores.get(item.id());
            if (s == null || s.isNaN()) {
                throw new ValidationException("评分维度“" + item.name() + "”尚未打分");
            }
            if (item.weight() <= 0) {
                throw new ValidationException("评分维度“" + item.name() + "”的权重必须大于 0");
            }
            if (item.maxScore() <= item.minScore()) {
                throw new ValidationException("评分维度“" + item.name() + "”的分值区间非法（最高分需大于最低分）");
            }
            if (s < item.minScore() || s > item.maxScore()) {
                throw new ValidationException(String.format("评分维度“%s”的得分 %.1f 超出区间 %.1f~%.1f",
                        item.name(), s, item.minScore(), item.maxScore()));
            }
            weightSum += item.weight();
        }
        double total = aggregate(items, scores);
        // 防御性处理浮点误差，四舍五入到 2 位小数
        return Math.round(total * 100.0) / 100.0;
    }

    /** 子类实现具体聚合算法；调用时输入已通过校验。 */
    protected abstract double aggregate(List<RubricItem> items, Map<Integer, Double> scores);

    static double weightSum(List<RubricItem> items) {
        double w = 0;
        for (RubricItem i : items) w += i.weight();
        return w;
    }
}
