package bank.card.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import bank.account.dto.AccountDTO;
import bank.account.service.AccountService;
import bank.card.dao.CardDAO;
import bank.card.dto.CardDTO;
import bank.card.dto.CardStatus;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.common.util.MoneyUtil;
import bank.common.util.PasswordUtil;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;

// 현호작성
public class CardService {

	// 카드 한도 상수선언
	public static final BigDecimal DEFAULT_LIMIT = new BigDecimal("1000000");
	public static final BigDecimal MAX_LIMIT = new BigDecimal("5000000");

	private final CardDAO cardDAO = new CardDAO();
	private final AccountService accountService = new AccountService();

	// 카드 발급 (한도를 비우면 100만원) -> 발급한 카드 반환
	public CardDTO issue(String memberId, long accountId, String pin, String pin2, String limitText) {
		PasswordUtil.checkPin(pin);
		if (!pin.equals(pin2)) {
			throw new BankException("카드 비밀번호 확인이 일치하지 않습니다.");
		}
		BigDecimal limit = (limitText == null || limitText.isBlank()) ? DEFAULT_LIMIT : parseLimit(limitText);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				AccountDTO account = accountService.owned(conn, memberId, accountId);
				if (!account.isActive() || !account.isWonAccount()) {
					throw new BankException("정상 상태의 입출금·저축 계좌에만 카드를 만들 수 있습니다.");
				}

				CardDTO dto = new CardDTO();
				dto.setAccountId(accountId);
				dto.setCardNumber(cardDAO.nextCardNumber(conn));
				dto.setCardPw(PasswordUtil.sha256(pin));
				dto.setCardLimit(limit);

				dto.setCardId(cardDAO.insert(conn, dto));
				dto.setAccountNumber(account.getAccountNumber());
				dto.setStatus(CardStatus.ACTIVE);
				conn.commit();
				Notifier.send(memberId, NotiType.INFO, "카드 " + dto.getCardNumber() + "이(가) 발급되었습니다. (연결 계좌 "
						+ account.getAccountNumber() + ")", "/card");
				return dto;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("카드 발급 중 오류가 발생했습니다.", e);
		}
	}

	// 내 카드 목록
	public List<CardDTO> getCards(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return cardDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("카드 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 사용 한도 변경
	public void updateLimit(String memberId, long cardId, String limitText) {
		BigDecimal limit = parseLimit(limitText);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				lockOwned(conn, memberId, cardId);
				cardDAO.updateLimit(conn, cardId, limit);
				conn.commit();

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("카드 한도 변경 중 오류가 발생했습니다.", e);
		}
	}

	// 분실 정지(LOCKED) / 정지 해제(ACTIVE)
	public void changeStatus(String memberId, long cardId, String statusText) {
		CardStatus status;
		if ("ACTIVE".equals(statusText)) {
			status = CardStatus.ACTIVE;
		} else if ("LOCKED".equals(statusText)) {
			status = CardStatus.LOCKED;
		} else {
			throw new BankException("잘못된 카드 상태입니다.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				CardDTO card = lockOwned(conn, memberId, cardId);
				if (card.getStatus() == status) {
					throw new BankException("이미 " + status.getLabel() + " 상태인 카드입니다.");
				}
				cardDAO.updateStatus(conn, cardId, status);
				conn.commit();
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.SECURITY, "카드 " + card.getCardNumber() + (status == CardStatus.LOCKED
						? "이(가) 분실 정지되었습니다." : "의 정지가 해제되어 다시 사용할 수 있습니다."), "/card");

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("카드 상태 변경 중 오류가 발생했습니다.", e);
		}
	}

	// 카드 비밀번호 변경 (현재 비밀번호 확인)
	public void changePin(String memberId, long cardId, String oldPin, String newPin, String newPin2) {
		PasswordUtil.checkPin(newPin);
		if (!newPin.equals(newPin2)) {
			throw new BankException("새 카드 비밀번호 확인이 일치하지 않습니다.");
		}
		if (newPin.equals(oldPin)) {
			throw new BankException("현재 비밀번호와 다른 비밀번호를 입력해주세요.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				CardDTO card = lockOwned(conn, memberId, cardId);
				if (!PasswordUtil.matches(oldPin, card.getCardPw())) {
					throw new BankException("현재 카드 비밀번호가 일치하지 않습니다.");
				}
				cardDAO.updatePassword(conn, cardId, PasswordUtil.sha256(newPin));
				conn.commit();
				Notifier.send(memberId, NotiType.SECURITY, "카드 " + card.getCardNumber() + " 비밀번호가 변경되었습니다. "
						+ "본인이 아니라면 고객센터에 알려주세요.", "/card");

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("카드 비밀번호 변경 중 오류가 발생했습니다.", e);
		}
	}

	// 카드 해지 (행은 지우지 않고 CLOSED로 남김)
	public void close(String memberId, long cardId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				CardDTO card = lockOwned(conn, memberId, cardId);
				cardDAO.updateStatus(conn, cardId, CardStatus.CLOSED);
				conn.commit();
				Notifier.send(memberId, NotiType.INFO, "카드 " + card.getCardNumber() + "이(가) 해지되었습니다.", "/card");

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("카드 해지 중 오류가 발생했습니다.", e);
		}
	}

	// 본인 카드 행잠금 (없거나 남의 카드·해지 카드면 예외)
	private CardDTO lockOwned(Connection conn, String memberId, long cardId) throws SQLException {
		CardDTO card = cardDAO.findOwnedForUpdate(conn, cardId, memberId);
		if (card == null) {
			throw new BankException("본인 카드가 아니거나 존재하지 않는 카드입니다.");
		}
		if (card.isClosed()) {
			throw new BankException("해지된 카드입니다.");
		}
		return card;
	}

	// 한도 입력 -> 0원 ~ 500만원
	private BigDecimal parseLimit(String text) {
		// 0원도 허용 (parseWon은 1원 이상만 받아서 따로 처리)
		if (text != null && text.replace(",", "").trim().equals("0")) {
			return BigDecimal.ZERO;
		}
		BigDecimal limit = MoneyUtil.parseWon(text);
		if (limit.compareTo(MAX_LIMIT) > 0) {
			throw new BankException("카드 한도는 0원 ~ " + MoneyUtil.won(MAX_LIMIT) + " 사이로 입력해주세요.");
		}
		return limit;
	}
}