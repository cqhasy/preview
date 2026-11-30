package edu.peerreview;

/** 操作对象不存在。 */
public class NotFoundException extends AppException {
    public NotFoundException(String message) { super(message); }
}
