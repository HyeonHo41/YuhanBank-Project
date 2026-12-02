package bank.gift.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import bank.account.dao.AccountDAO;
import bank.account.dto.AccountDTO;
import bank.account.dto.TransactionDTO;
import bank.account.dto.TxType;
import bank.account.service.AccountService;
import bank.account.service.MoneyService;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.common.util.MoneyUtil;
import bank.gift.dao.GiftDAO;
import bank.gift.dto.GiftDTO;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;
import bank.security.dto.OtpPurpose;
import bank.security.service.OtpManager;

// 현호작성
public class GiftService {

	public static final BigDecimal TAX_RATE = new BigDecimal("30");   // 증여 차감률 %

	private final AccountDAO accountDAO = new AccountDAO();
	private final GiftDAO giftDAO = new GiftDAO();
	private final AccountService accountService = new AccountService();
	private final MoneyService moneyService = new MoneyService();

	// 증여 (계좌번호 + 이름 확인 -> 원금 출금, 30% 차감 후 70% 입금) -> 증여 기록 반환
	public GiftDTO send(String memberId, long fromId, String pin, String toNumber, String receiverName,
			String amountText, String otp) {
		BigDecimal amount = MoneyUtil.parseWon(amountText);
		String name = (receiverName == null) ? "" : receiverName.replace(" ", "");
		if (name.isEmpty()) {
			throw new BankException("받는 분 이름을 입력해주세요.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				AccountDTO to = accountService.findByNumber(conn, toNumber);
				long toId = to.getAccountId();
				if (toId == fromId) {
					throw new BankException("같은 계좌로는 증여할 수 없습니다.");
				}
				if (to.getMemberId().equals(memberId)) {
					throw new BankException("본인 계좌로는 증여할 수 없습니다. 내 계좌끼리는 계좌이체를 이용해주세요.");
				}

				// 교착상태 방지 -> 번호 순서대로 잠금
				moneyService.lock(conn, Math.min(fromId, toId));
				moneyService.lock(conn, Math.max(fromId, toId));

				// 이름 확인 (계좌 주인과 다르면 잘못 보내는 것 -> 비밀번호 확인 전에 막음)
				String toName = accountDAO.findOwnerName(conn, toId);
				if (toName == null || !toName.replace(" ", "").equals(name)) {
					throw new BankException("받는 분 이름이 계좌 주인과 일치하지 않습니다.");
				}

				AccountDTO from = accountService.verifyPin(conn, memberId, fromId, pin);
				if (!from.isWonAccount()) {
					throw new BankException("입출금·저축 계좌에서만 증여할 수 있습니다.");
				}
				if (!to.isActive() || !to.isWonAccount()) {
					throw new BankException("받는 계좌(" + to.getAccountNumber() + ")는 증여를 받을 수 없는 계좌입니다.");
				}
				accountService.checkDailyLimit(conn, fromId, amount);
				OtpManager.verifyIfLarge(memberId, OtpPurpose.GIFT, amount, otp);

				BigDecimal tax = MoneyUtil.percent(amount, TAX_RATE);
				BigDecimal receive = amount.subtract(tax);
				String fromName = accountDAO.findOwnerName(conn, fromId);

				String groupId = moneyService.transfer(conn,
						new TransactionDTO(fromId, TxType.GIFT_OUT, amount, "증여 → " + toName),
						new TransactionDTO(toId, TxType.GIFT_IN, receive, "증여 ← " + fromName));

				GiftDTO gift = new GiftDTO();
				gift.setFromAccountId(fromId);
				gift.setToAccountId(toId);
				gift.setReceiverName(toName);
				gift.setGiftAmount(amount);
				gift.setTaxRate(TAX_RATE);
				gift.setTaxAmount(tax);
				gift.setReceiveAmount(receive);
				gift.setTransferGroupId(groupId);
				giftDAO.insert(conn, gift);
				conn.commit();

				Notifier.send(to.getMemberId(), NotiType.MONEY, fromName + "님이 " + MoneyUtil.won(amount) + "을 증여했습니다. "
						+ "차감 " + MoneyUtil.won(tax) + " 후 " + MoneyUtil.won(receive) + "이 입금되었습니다. (입금 계좌 "
						+ to.getAccountNumber() + ")", "/gift?tab=history");
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.MONEY, toName + "님에게 " + MoneyUtil.won(amount) + " 증여 완료 → "
						+ "차감 " + MoneyUtil.won(tax) + ", 실제 입금 " + MoneyUtil.won(receive) + " (출금 계좌 "
						+ from.getAccountNumber() + ")", "/gift?tab=history");
				return gift;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("증여 처리 중 오류가 발생했습니다.", e);
		}
	}

	// 내가 보내거나 받은 증여 내역
	public List<GiftDTO> getHistory(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return giftDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("증여 내역 조회 중 오류가 발생했습니다.", e);
		}
	}
}
