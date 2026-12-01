package bank.account.dao;

import java.sql.Connection;
import java.sql.SQLException;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;

// DB 연결과 트랜잭션 처리.
public final class Db {
    private Db() { }

    @FunctionalInterface
    public interface Work<T> {
        T run(Connection conn) throws Exception;
    }

    public static <T> T read(Work<T> work) {
        try (Connection conn = DBUtil.getConnection()) {
            return work.run(conn);
        } catch (BankException e) {
            throw e;
        } catch (Exception e) {
            throw new BankException("DB 조회 중 오류가 발생했습니다.", e);
        }
    }

    // 잔액과 거래내역을 함께 저장하거나 취소.
    public static <T> T tx(Work<T> work) {
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                T result = work.run(conn);
                conn.commit();
                return result;
            } catch (Exception e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                if (e instanceof BankException) throw (BankException) e;
                throw new BankException("DB 거래 처리 중 오류가 발생했습니다.", e);
            }
        } catch (SQLException e) {
            throw new BankException("DB 연결 또는 처리 오류", e);
        }
    }
}
