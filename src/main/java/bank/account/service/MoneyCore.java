package bank.account.service;

import bank.maintenance.service.MaintenanceService;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

import bank.common.exception.BankException;
import bank.account.dao.AccountDAO.TransactionDAO;
import bank.common.util.DBUtil;
import bank.common.util.MoneyUtil;
import bank.common.util.TxType;
import bank.account.dao.Db;

// 입금·출금·이체 및 거래내역 처리.
public class MoneyCore {

    private final TransactionDAO transactionDAO =
            new TransactionDAO();

    public record AccountRow(
            long id,
            String memberId,
            String number,
            BigDecimal balance,
            String status) { }

    public BigDecimal balance(String memberId, long accountId) {
        return Db.read(conn -> {
            verifyOwner(conn, memberId, accountId);

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT BALANCE FROM ACCOUNT WHERE ACCOUNT_ID=?")) {

                ps.setLong(1, accountId);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new BankException("존재하지 않는 계좌입니다.");
                    }

                    return rs.getBigDecimal(1);
                }
            }
        });
    }

    public BigDecimal deposit(String memberId, long accountId,
                              BigDecimal amount) {

        return Db.tx(conn -> {
            verifyOwner(conn, memberId, accountId);

            return credit(conn, accountId, amount,
                    "DEPOSIT", null, "일반 입금");
        });
    }

    public BigDecimal withdraw(String memberId, long accountId,
                               BigDecimal amount) {

        return Db.tx(conn -> {
            verifyOwner(conn, memberId, accountId);

            return debit(conn, accountId, amount,
                    "WITHDRAW", null, "일반 출금");
        });
    }

    public String transfer(String memberId, long fromId,
                           long toId, BigDecimal amount) {

        return Db.tx(conn -> transferInTx(
                conn, memberId, fromId, toId, amount,
                null, "일반 계좌이체"));
    }

    // 계좌이체와 거래내역을 하나의 트랜잭션으로 처리.
    public String transferInTx(Connection conn, String memberId,
                               long fromId, long toId,
                               BigDecimal amount, String sourcePrefix,
                               String description) throws SQLException {

        MoneyUtil.positive(amount);

        // 회원 정보 누락 방지.
        if (memberId == null || memberId.isBlank()) {
            throw new BankException("로그인한 회원 정보가 없습니다.");
        }

        if (fromId == toId) {
            throw new BankException("동일한 계좌로 이체할 수 없습니다.");
        }

        MaintenanceService.requireOpen(conn);

        // 교착 상태를 줄이기 위해 계좌 ID 순서로 잠금.
        AccountRow first = lock(conn, Math.min(fromId, toId));
        AccountRow second = lock(conn, Math.max(fromId, toId));

        AccountRow from = first.id == fromId ? first : second;
        AccountRow to = first.id == toId ? first : second;

        // 송금 계좌의 소유권 확인.
        if (!memberId.equals(from.memberId)) {
            throw new BankException("다른 회원의 계좌에서 이체할 수 없습니다.");
        }

        requireActive(from);
        requireActive(to);

        // MoneyUtil을 이용한 잔액 계산 및 잔액 부족 검사.
        BigDecimal fromAfter = MoneyUtil.subtract(
                from.balance, amount);

        BigDecimal toAfter = MoneyUtil.add(
                to.balance, amount);

        // 이체 후 최대 잔액 범위 검사.
        validateBalance(fromAfter);
        validateBalance(toAfter);

        setBalance(conn, fromId, fromAfter);
        setBalance(conn, toId, toAfter);

        String group = UUID.randomUUID().toString(); // 이체 거래 묶음 식별자.

        String outKey = sourcePrefix == null
                ? null : sourcePrefix + ":OUT";

        String inKey = sourcePrefix == null
                ? null : sourcePrefix + ":IN";

        history(conn, fromId, "TRANSFER_OUT",
                amount, fromAfter, toId,
                group, outKey, description);

        history(conn, toId, "TRANSFER_IN",
                amount, toAfter, fromId,
                group, inKey, description);

        return group;
    }

    // DB 트랜잭션 내부에서 호출하는 공통 입출금 처리.
    public BigDecimal debit(Connection conn, long accountId,
                            BigDecimal amount, TxType type,
                            String sourceKey, String description)
            throws SQLException {

        return debit(conn, accountId, amount,
                type.name(), sourceKey, description);
    }

    public BigDecimal credit(Connection conn, long accountId,
                             BigDecimal amount, TxType type,
                             String sourceKey, String description)
            throws SQLException {

        return credit(conn, accountId, amount,
                type.name(), sourceKey, description);
    }

    // 계좌 잔액 차감 및 거래내역 기록.
    public BigDecimal debit(Connection conn, long accountId,
                            BigDecimal amount, String type,
                            String sourceKey, String description)
            throws SQLException {

        MoneyUtil.positive(amount);

        validateType(type); // 거래 유형 검사.

        MaintenanceService.requireOpen(conn);

        AccountRow account = lock(conn, accountId);

        requireActive(account);

        // 잔액 부족 검사 및 잔액 차감.
        BigDecimal after = MoneyUtil.subtract(
                account.balance, amount);

        validateBalance(after);

        setBalance(conn, accountId, after);

        history(conn, accountId, type, amount, after,
                null, null, sourceKey, description);

        return after;
    }

    // 계좌 잔액 증가 및 거래내역 기록.
    public BigDecimal credit(Connection conn, long accountId,
                             BigDecimal amount, String type,
                             String sourceKey, String description)
            throws SQLException {

        MoneyUtil.positive(amount);

        validateType(type); // 거래 유형 검사.

        MaintenanceService.requireOpen(conn);

        AccountRow account = lock(conn, accountId);

        requireActive(account);

        // 입금 후 잔액 계산.
        BigDecimal after = MoneyUtil.add(
                account.balance, amount);

        // 최대 잔액 범위 초과 방지.
        validateBalance(after);

        setBalance(conn, accountId, after);

        history(conn, accountId, type, amount, after,
                null, null, sourceKey, description);

        return after;
    }

    public void verifyOwner(Connection conn, String memberId,
                            long accountId) throws SQLException {

        if (memberId == null || memberId.isBlank()) {
            throw new BankException("로그인한 회원 정보가 없습니다.");
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MEMBER_ID FROM ACCOUNT WHERE ACCOUNT_ID=?")) {

            ps.setLong(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new BankException("존재하지 않는 계좌입니다.");
                }

                if (!memberId.equals(rs.getString(1))) {
                    throw new BankException("본인 소유의 계좌가 아닙니다.");
                }
            }
        }
    }

    private AccountRow lock(Connection c, long id)
            throws SQLException {

        return transactionDAO.lockForUpdate(c, id);
    }

    private static void requireActive(AccountRow a) {

        if (!"ACTIVE".equals(a.status)) {
            throw new BankException(
                    "사용할 수 없는 계좌입니다: " + a.number);
        }
    }

    // 계좌 잔액의 허용 범위 검사.
    private static void validateBalance(BigDecimal balance) {

        if (balance == null
                || balance.signum() < 0
                || balance.scale() > 2
                || balance.precision() - balance.scale() > 13) {

            throw new BankException("계좌 잔액의 허용 범위를 초과했습니다.");
        }
    }

    // 올바른 거래 유형인지 검사.
    private static void validateType(String type) {

        if (type == null || type.isBlank()) {
            throw new BankException("거래 유형이 입력되지 않았습니다.");
        }

        try {
            TxType.valueOf(type);
        } catch (IllegalArgumentException e) {
            throw new BankException("올바르지 않은 거래 유형입니다.");
        }
    }

    private void setBalance(Connection c, long id,
                            BigDecimal after) throws SQLException {

        transactionDAO.changeBalance(c, id, after);
    }

    private void history(Connection c, long id, String type,
                         BigDecimal amount, BigDecimal after,
                         Long relatedId, String group,
                         String sourceKey, String description)
            throws SQLException {

        transactionDAO.writeHistory(c, id, type, amount,
                after, relatedId, group, sourceKey, description);
    }

    // 회원별 거래내역 조회.
    public java.util.List<bank.account.dto.AccountDTO.TransactionDTO>
            records(String memberId, long accountId) {

        try (Connection conn = DBUtil.getConnection()) {

            // 다른 회원의 거래내역 조회 방지.
            verifyOwner(conn, memberId, accountId);

            return transactionDAO.list(conn, memberId, accountId);

        } catch (SQLException e) {
            throw new BankException(
                    "거래내역 조회 중 오류가 발생했습니다.", e);
        }
    }
}