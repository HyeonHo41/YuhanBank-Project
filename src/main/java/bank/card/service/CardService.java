package bank.card.service;

import bank.account.service.AccountService;
import bank.account.service.MoneyCore;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import bank.common.exception.BankException;
import bank.card.dao.CardDAO;
import bank.common.util.DBUtil;
import bank.common.util.PasswordUtil;
import bank.maintenance.service.MaintenanceService;
import bank.account.dao.Sql;
import bank.account.dao.Db;

// 카드 발급 및 목록 조회.
public class CardService {

    private final CardDAO cardDAO =
            new CardDAO();

private final MoneyCore banking;

    public CardService(MoneyCore banking) { this.banking = banking; }

    // 계좌에 연결된 카드번호 생성.
    public String issue(String memberId, long accountId, String pin, BigDecimal limit) {
        PasswordUtil.checkPin(pin);
        if (limit == null || limit.signum() < 0 || limit.scale() > 2
                || limit.precision() - limit.scale() > 13)
            throw new BankException("카드 한도는 0원 이상이어야 합니다.");
        return Db.tx(conn -> {
            MaintenanceService.requireOpen(conn);
            // 계좌 소유자와 상태 확인.
            banking.verifyOwner(conn, memberId, accountId);
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT STATUS FROM ACCOUNT WHERE ACCOUNT_ID=? FOR UPDATE")) {
                ps.setLong(1, accountId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (!"ACTIVE".equals(rs.getString(1)))
                        throw new BankException("사용할 수 없는 계좌에는 카드를 발급할 수 없습니다.");
                }
            }
            long number = AccountService.sequence(conn, "SEQ_CARD_NO");
            // 카드번호 생성.
            String digits = String.format("%012d", number);
            String cardNumber = "5310-" + digits.substring(0, 4) + "-"
                    + digits.substring(4, 8) + "-" + digits.substring(8);
            cardDAO.create(conn,accountId,cardNumber,PasswordUtil.sha256(pin),limit);
            return cardNumber;
        });
    }

    // 회원별 카드 조회.
    public java.util.List<bank.card.dto.CardDTO> cards(String memberId) {
        try (java.sql.Connection conn = DBUtil.getConnection()) {
            return cardDAO.list(conn, memberId);
        } catch (java.sql.SQLException e) {
            throw new BankException("카드 조회 중 오류가 발생했습니다.", e);
        }
    }
}
