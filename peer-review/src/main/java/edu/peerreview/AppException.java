package edu.peerreview;

/** 应用统一的非受检异常基类：GUI 层只需捕获它并提示用户。 */
public class AppException extends RuntimeException {
    public AppException(String message) { super(message); }
    public AppException(String message, Throwable cause) { super(message, cause); }
}
