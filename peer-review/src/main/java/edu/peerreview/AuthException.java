package edu.peerreview;

/** 登录失败、越权操作（学生操作他人任务、学生进入教师功能等）。 */
public class AuthException extends AppException {
    public AuthException(String message) { super(message); }
}
