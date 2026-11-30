package edu.peerreview.rule;

import edu.peerreview.model.RubricItem;

import java.util.List;
import java.util.Map;

/**
 * 评分计算策略（第 6/9 章 策略模式）。
 * <p>
 * 重构前：ReviewService 中一个 60 行的 if/else 方法按 “strategy” 字符串分支计算；
 * 重构后：每种算法一个类，新增算法无需修改已有代码（开闭原则）。
 */
public interface ScoringStrategy {

    /** 策略名（与配置项 scoring.strategy 对应）。 */
    String name();

    /**
     * 根据各评分维度得分计算加权总分（0~100）。
     *
     * @param items  评分细则（含权重与区间）
     * @param scores rubricItemId -> 得分
     * @return 加权总分，保留 2 位小数
     * @throws edu.peerreview.ValidationException 缺少某维度得分 / 得分越界 / 权重非法
     */
    double compute(List<RubricItem> items, Map<Integer, Double> scores);
}
