package edu.peerreview.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 作业实体，内嵌评分细则列表（聚合关系：作业 1..1..* 评分细则）。
 */
public record Assignment(int id, int courseId, String courseName, String title, String description,
                         boolean blindReview, int reviewsPerSubmission,
                         LocalDateTime reviewOpenTime, LocalDateTime reviewDeadline,
                         String attachmentPath, LocalDateTime createdAt, List<RubricItem> rubricItems) {

    /** 互评窗口是否开启（当前时间在 [open, deadline] 内；未设置则不限制）。 */
    public boolean isReviewOpen(LocalDateTime now) {
        if (reviewOpenTime != null && now.isBefore(reviewOpenTime)) return false;
        if (reviewDeadline != null && now.isAfter(reviewDeadline)) return false;
        return true;
    }
}
