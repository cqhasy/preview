package edu.peerreview.model;

import java.time.LocalDateTime;

/**
 * 互评任务实体。刻意不包含被评作业作者信息：盲评逻辑在业务层决定是否向界面暴露作者姓名。
 */
public record ReviewTask(int id, int assignmentId, String assignmentTitle, boolean blindReview,
                         int submissionId, int reviewerId, String reviewerName,
                         TaskStatus status, LocalDateTime createdAt) {
}
