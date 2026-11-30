package edu.peerreview.model;

/** 互评任务状态：待互评 -> 已完成互评（单向流转）。 */
public enum TaskStatus {
    PENDING("待互评"), COMPLETED("已完成互评");

    private final String label;
    TaskStatus(String label) { this.label = label; }

    public String label() { return label; }

    public static TaskStatus fromString(String s) {
        try {
            return valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("未知任务状态：" + s);
        }
    }
}
