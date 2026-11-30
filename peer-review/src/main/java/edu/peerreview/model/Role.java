package edu.peerreview.model;

/** 系统角色：教师 / 学生。 */
public enum Role {
    TEACHER, STUDENT;

    public static Role fromString(String s) {
        try {
            return valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("未知角色：" + s);
        }
    }
}
