package edu.peerreview.model;

/**
 * 评分细则项：一个评分维度（如“完整性”），含权重与分值区间 [minScore, maxScore]。
 */
public record RubricItem(int id, int assignmentId, int seq, String name, String description,
                         double weight, double minScore, double maxScore) {

    /** 分值区间长度。 */
    public double range() { return maxScore - minScore; }
}
