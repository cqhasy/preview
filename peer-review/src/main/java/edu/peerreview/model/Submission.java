package edu.peerreview.model;

import java.time.LocalDateTime;

/**
 * 作业提交实体。
 *
 * @param studentName 提交人姓名（JOIN 查询得到；盲评场景下由业务层决定是否暴露给界面）
 */
public record Submission(int id, int assignmentId, String assignmentTitle, int studentId, String studentName,
                         String content, String attachmentPath, LocalDateTime submittedAt) {
}
