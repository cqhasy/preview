package edu.peerreview;

/**
 * 输入校验失败（空提交、非法时间、分数越界、正则语法错误等）。
 * <p>
 * 同时继承 IllegalArgumentException：工具类（ValidationUtil / RegexUtil）抛出的就是它，
 * GUI 层既能按 AppException 体系统一提示，也能兼容只捕获 IllegalArgumentException 的调用方。
 */
public class ValidationException extends IllegalArgumentException {
    public ValidationException(String message) { super(message); }
}
