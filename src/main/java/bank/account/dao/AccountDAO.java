package bank.account.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.*;
import bank.common.exception.BankException;
import bank.account.service.MoneyCore.AccountRow;
import bank.account.dao.Sql;
import bank.account.dto.AccountDTO;

// 계좌 정보 조회 및 수정 SQL 처리.
public class AccountDAO {

    public List<AccountDTO> list(Connection conn, String memberId)
            throws SQLException {
        String sql = "SELECT ACCOUNT_ID, ACCOUNT_NUMBER, BALANCE, ACCOUNT_TYPE, "
                + "STATUS, PIN_FAIL_CNT FROM ACCOUNT "
                + "WHERE MEMBER_ID = ? ORDER BY ACCOUNT_ID";
        List<AccountDTO> result = new ArrayList<>();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new AccountDTO(
                            rs.getLong("ACCOUNT_ID"),
                            rs.getString("ACCOUNT_NUMBER"),
                            rs.getBigDecimal("BALANCE"),
                            rs.getString("ACCOUNT_TYPE"),
                            rs.getString("STATUS"),
                            rs.getInt("PIN_FAIL_CNT")));
                }
            }
        }
        return result;
    }

    // 본인 명의의 일반 계좌 확인.
    public void requireStandardOwn(Connection conn, String memberId, long accountId)
            throws SQLException {
        String sql = "SELECT ACCOUNT_TYPE, STATUS FROM ACCOUNT "
                + "WHERE ACCOUNT_ID = ? AND MEMBER_ID = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setString(2, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new BankException("본인 소유의 계좌가 아닙니다.");
                }
                if (!"ACTIVE".equals(rs.getString("STATUS"))) {
                    throw new BankException("정상 계좌만 이용할 수 있습니다.");
                }
                if (!Set.of("CHECKING", "SAVINGS").contains(rs.getString("ACCOUNT_TYPE"))) {
                    throw new BankException("외화·청약 계좌는 해당 전용 서비스에서 처리해야 합니다.");
                }
            }
        }
    }

    // 계좌번호로 수취 계좌 조회.
    public long findStandardRecipient(Connection conn, String accountNumber)
            throws SQLException {
        String sql = "SELECT ACCOUNT_ID, ACCOUNT_TYPE, STATUS "
                + "FROM ACCOUNT WHERE ACCOUNT_NUMBER = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new BankException("받는 계좌번호가 존재하지 않습니다.");
                }
                if (!"ACTIVE".equals(rs.getString("STATUS"))
                        || !Set.of("CHECKING", "SAVINGS")
                        .contains(rs.getString("ACCOUNT_TYPE"))) {
                    throw new BankException("입금 가능한 일반 계좌가 아닙니다.");
                }
                return rs.getLong("ACCOUNT_ID");
            }
        }
    }

    // 계좌번호와 비밀번호 해시 저장.
    public void create(Connection conn, String memberId, String accountNumber,
            String passwordHash, String accountType) throws SQLException {
        String sql = "INSERT INTO ACCOUNT "
                + "(MEMBER_ID, ACCOUNT_NUMBER, ACCOUNT_PASSWORD, BALANCE, ACCOUNT_TYPE) "
                + "VALUES (?, ?, ?, 0, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, memberId);
            ps.setString(2, accountNumber);
            ps.setString(3, passwordHash);
            ps.setString(4, accountType);
            if (ps.executeUpdate() != 1) {
                throw new BankException("계좌 생성에 실패했습니다.");
            }
        }
    }



    public static class TransactionDAO {
    
            public List<AccountDTO.TransactionDTO> list(Connection conn,
                    String memberId, long accountId) throws SQLException {
                String sql = "SELECT T.TRANSACTION_ID, T.ACCOUNT_ID, T.TRANSACTION_TYPE, "
                        + "T.AMOUNT, T.BALANCE_AFTER, T.DESCRIPTION, T.TRANSACTION_DATE "
                        + "FROM TRANSACTION_HISTORY T "
                        + "JOIN ACCOUNT A ON T.ACCOUNT_ID = A.ACCOUNT_ID "
                        + "WHERE A.MEMBER_ID = ? AND A.ACCOUNT_ID = ? "
                        + "ORDER BY T.TRANSACTION_DATE DESC, T.TRANSACTION_ID DESC "
                        + "FETCH FIRST 100 ROWS ONLY";
                List<AccountDTO.TransactionDTO> result = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, memberId);
                    ps.setLong(2, accountId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            result.add(new AccountDTO.TransactionDTO(
                                    rs.getLong(1), rs.getLong(2), rs.getString(3),
                                    rs.getBigDecimal(4), rs.getBigDecimal(5),
                                    rs.getString(6), rs.getTimestamp(7).toLocalDateTime()));
                        }
                    }
                }
                return result;
            }
    
            // 동시 거래 방지를 위한 계좌 행 잠금.
            public AccountRow lockForUpdate(Connection conn, long accountId) throws SQLException {
                String sql = "SELECT ACCOUNT_ID, MEMBER_ID, ACCOUNT_NUMBER, BALANCE, STATUS "
                        + "FROM ACCOUNT WHERE ACCOUNT_ID = ? FOR UPDATE";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, accountId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new BankException("계좌가 존재하지 않습니다.");
                        }
                        return new AccountRow(rs.getLong(1), rs.getString(2),
                                rs.getString(3), rs.getBigDecimal(4), rs.getString(5));
                    }
                }
            }
    
            public void changeBalance(Connection conn, long accountId,
                    BigDecimal balanceAfter) throws SQLException {
                String sql = "UPDATE ACCOUNT SET BALANCE = ? WHERE ACCOUNT_ID = ?";
                if (Sql.update(conn, sql, balanceAfter, accountId) != 1) {
                    throw new BankException("계좌 잔액을 변경할 수 없습니다.");
                }
            }
    
            public void writeHistory(Connection conn, long accountId, String type,
                    BigDecimal amount, BigDecimal balanceAfter, Long relatedId,
                    String transferGroup, String sourceKey, String description)
                    throws SQLException {
                String sql = "INSERT INTO TRANSACTION_HISTORY "
                        + "(ACCOUNT_ID, TRANSACTION_TYPE, AMOUNT, BALANCE_AFTER, "
                        + "RELATED_ACCOUNT_ID, TRANSFER_GROUP_ID, SOURCE_KEY, DESCRIPTION) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                int count = Sql.update(conn, sql, accountId, type, amount,
                        balanceAfter, relatedId, transferGroup, sourceKey, description);
                if (count != 1) {
                    throw new BankException("거래 내역을 저장할 수 없습니다.");
                }
            }
        }
}
