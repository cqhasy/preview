package edu.peerreview.model;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 一条互评记录：各维度得分 + 加权总分 + 人工评语。
 * AI 参考意见不在此记录中 —— AI 输出永远不会作为互评结果保存。
 */
public record ReviewRecord(int id, int taskId, int submissionId, int reviewerId, String reviewerName,
                           double totalScore, String comment, Map<Integer, Double> scoresByRubricItemId,
                           LocalDateTime createdAt) {
}
