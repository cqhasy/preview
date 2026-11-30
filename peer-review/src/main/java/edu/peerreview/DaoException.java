package edu.peerreview;

/** 数据库访问异常：包装 SQLException / 连接失败，供 GUI 统一提示。 */
public class DaoException extends AppException {
    public DaoException(String message, Throwable cause) { super(message, cause); }
}
