package edu.peerreview.model;

import java.time.LocalDateTime;

/** 课程实体。 */
public record Course(int id, String code, String name, int teacherId, String teacherName,
                     String semester, String description, LocalDateTime createdAt, int studentCount) {
}
