package edu.peerreview.model;

import java.time.LocalDateTime;

/**
 * 用户实体（第 3 章 ADT）。不可变记录类型：口令只保存散列，不保存明文。
 */
public record User(int id, String username, String passwordHash, String displayName,
                   Role role, String studentNo, LocalDateTime createdAt) {

    public boolean isTeacher() { return role == Role.TEACHER; }

    /** 用于界面的展示名。 */
    public String label() {
        return role == Role.STUDENT && studentNo != null ? displayName + "(" + studentNo + ")" : displayName;
    }
}
