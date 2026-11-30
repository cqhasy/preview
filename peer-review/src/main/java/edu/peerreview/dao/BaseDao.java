package edu.peerreview.dao;

import java.sql.Connection;
import java.sql.SQLException;

/** DAO 公共基类：统一连接获取 / 释放与异常翻译。 */
abstract class BaseDao {

    /** 非事务执行（单条语句或只读查询）。 */
    protected <T> T query(ConnectionManager.SqlCall<T> call) {
        try (Connection c = ConnectionManager.getInstance().open()) {
            return call.run(c);
        } catch (SQLException e) {
            throw Jdbc.translate(e);
        }
    }

    /** 事务执行（多条写语句）。 */
    protected <T> T tx(ConnectionManager.SqlCall<T> call) {
        return ConnectionManager.getInstance().inTransaction(call);
    }

    /** 仅执行写操作、不返回结果的事务。 */
    protected void txVoid(ConnectionManager.SqlCall<Void> call) {
        tx(call);
    }
}
