package bank.account.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import bank.common.exception.BankException;
import bank.account.dao.AccountDAO;
import bank.common.util.DBUtil;
import bank.common.util.PasswordUtil;
import bank.maintenance.service.MaintenanceService;
import bank.account.dao.Sql;
import bank.account.dao.Db;

// 계좌 개설·해지 및 비밀번호 검증.
public class AccountService {

    private final AccountDAO accountDAO =
            new AccountDAO();

// 정상 회원의 계좌 개설 처리.
    public String createAccount(String memberId, String pin, String type) {
        PasswordUtil.checkPin(pin);
        if (!List.of("CHECKING", "SAVINGS").contains(type))
            throw new BankException("일반 계좌 개설은 CHECKING/SAVINGS만 가능합니다. ");
        return Db.tx(conn -> createAccountInTx(conn, memberId, pin, type));
    }

    // 부가 정보 저장과 계좌 개설을 같은 트랜잭션으로 처리.
    public String createAccountInTx(Connection conn, String memberId, String pin, String type)
            throws SQLException {
        PasswordUtil.checkPin(pin);
        if (!List.of("CHECKING", "SAVINGS", "FOREIGN", "SUBSCRIPTION").contains(type))
            throw new BankException("허용되지 않은 계좌 종류입니다.");
        MaintenanceService.requireOpen(conn);
        String status;
        try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT MEMBER_STATUS FROM MEMBER WHERE MEMBER_ID=? FOR UPDATE")) {
                ps.setString(1, memberId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new BankException("MEMBER 테이블에 회원이 존재하지 않습니다.");
                    status = rs.getString(1);
                }
            }
            if (!"ACTIVE".equals(status)) throw new BankException("활성 회원만 계좌를 생성할 수 있습니다.");
            long next = sequence(conn, "SEQ_ACCOUNT_NO");
            String number = "110-" + String.format("%08d", next);
            accountDAO.create(conn,memberId,number,PasswordUtil.sha256(pin),type);
            return number;
    }

    // 계좌번호 시퀀스 값 조회.
    public static long sequence(Connection conn, String name) throws SQLException {
        // 허용된 시퀀스만 조회.
        if (!"SEQ_ACCOUNT_NO".equals(name) && !"SEQ_CARD_NO".equals(name))
            throw new IllegalArgumentException("허용되지 않은 시퀀스입니다.");
        try (PreparedStatement ps = conn.prepareStatement("SELECT " + name + ".NEXTVAL FROM DUAL");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    // 계좌 비밀번호 확인 및 실패 횟수 관리.
    public boolean checkPin(String memberId, long accountId, String suppliedPin) {
        // 잘못된 비밀번호 형식도 실패 횟수에 포함.
        return Db.tx(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT ACCOUNT_PASSWORD, PIN_FAIL_CNT, STATUS FROM ACCOUNT "
                    + "WHERE ACCOUNT_ID=? AND MEMBER_ID=? FOR UPDATE")) {
                ps.setLong(1, accountId);
                ps.setString(2, memberId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new BankException("본인 계좌가 아닙니다.");
                    String hash = rs.getString(1);
                    int count = rs.getInt(2);
                    String status = rs.getString(3);
                    if (!"ACTIVE".equals(status)) throw new BankException("잠금 또는 해지된 계좌입니다.");
                    if (suppliedPin != null && suppliedPin.matches("[0-9]{4}")
                            && hash.equalsIgnoreCase(PasswordUtil.sha256(suppliedPin))) {
                        Sql.update(conn, "UPDATE ACCOUNT SET PIN_FAIL_CNT=0 WHERE ACCOUNT_ID=?", accountId);
                        return true;
                    }
                    int newCount = Math.min(5, count + 1);
                    Sql.update(conn, "UPDATE ACCOUNT SET PIN_FAIL_CNT=?, STATUS=? WHERE ACCOUNT_ID=?",
                            newCount, newCount >= 5 ? "LOCKED" : "ACTIVE", accountId);
                    return false;
                }
            }
        });
    }
    // 계좌 해지 조건 확인 후 상태 변경.
    public void closeAccount(String memberId, long accountId) {
        Db.tx(conn -> {
            MaintenanceService.requireOpen(conn);
            // 해지 처리 중 계좌 행 잠금.
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT BALANCE, STATUS FROM ACCOUNT WHERE ACCOUNT_ID=? AND MEMBER_ID=? FOR UPDATE")) {
                ps.setLong(1, accountId);
                ps.setString(2, memberId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new BankException("본인 계좌가 아닙니다.");
                    if (!"ACTIVE".equals(rs.getString("STATUS")))
                        throw new BankException("정상 계좌만 해지할 수 있습니다.");
                    if (rs.getBigDecimal("BALANCE").signum() != 0)
                        throw new BankException("잔액이 0원이어야 계좌를 해지할 수 있습니다.");
                }
            }
            String dependents =
                  "SELECT (SELECT COUNT(*) FROM CARD WHERE ACCOUNT_ID=? AND STATUS<>'CLOSED') "
                + "+ (SELECT COUNT(*) FROM RESERVED_TRANSFER WHERE FROM_ACCOUNT_ID=? AND STATUS='WAITING') "
                + "+ (SELECT COUNT(*) FROM AUTO_TRANSFER WHERE FROM_ACCOUNT_ID=? AND STATUS='ACTIVE') "
                + "+ (SELECT COUNT(*) FROM SAVINGS WHERE ACCOUNT_ID=? AND STATUS='ACTIVE') "
                + "+ (SELECT COUNT(*) FROM TERM_DEPOSIT WHERE ACCOUNT_ID=? AND STATUS='ACTIVE') "
                + "FROM DUAL";
            try (PreparedStatement ps = conn.prepareStatement(dependents)) {
                for (int i=1;i<=5;i++) ps.setLong(i, accountId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getLong(1) > 0)
                        throw new BankException("연결된 카드·예약이체·자동이체·적금·예금을 먼저 종료하세요.");
                }
            }
            if (Sql.update(conn, "UPDATE ACCOUNT SET STATUS='CLOSED' WHERE ACCOUNT_ID=? AND MEMBER_ID=? AND STATUS='ACTIVE'",
                    accountId, memberId) != 1) throw new BankException("계좌 해지에 실패했습니다.");
            return null;
        });
    }

    // 본인 계좌 확인.
    public void requireOwnStandardAccount(String memberId, long accountId) {
        try (Connection conn = DBUtil.getConnection()) {
            accountDAO.requireStandardOwn(conn, memberId, accountId);
        } catch (SQLException e) {
            throw new BankException("계좌 조회 중 오류가 발생했습니다.", e);
        }
    }

    // 계좌번호로 계좌 ID 조회.
    public long recipientAccountId(String accountNumber) {
        try (Connection conn = DBUtil.getConnection()) {
            return accountDAO.findStandardRecipient(conn, accountNumber);
        } catch (SQLException e) {
            throw new BankException("수취 계좌 조회 중 오류가 발생했습니다.", e);
        }
    }

    // 회원별 계좌 조회.
    public java.util.List<bank.account.dto.AccountDTO> accounts(String memberId) {
        try (Connection conn = DBUtil.getConnection()) {
            return accountDAO.list(conn, memberId);
        } catch (SQLException e) {
            throw new BankException("계좌 목록 조회 중 오류가 발생했습니다.", e);
        }
    }
}
