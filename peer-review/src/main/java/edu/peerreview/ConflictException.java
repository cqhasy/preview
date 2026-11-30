package edu.peerreview;

/** 业务状态冲突：重复评审、重复分配、删除已有下级数据的对象等。 */
public class ConflictException extends AppException {
    public ConflictException(String message) { super(message); }
}
