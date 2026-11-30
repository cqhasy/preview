package edu.peerreview;

/** AI 接口调用失败（网络、鉴权、响应格式）。 */
public class AiException extends AppException {
    public AiException(String message, Throwable cause) { super(message, cause); }
}
