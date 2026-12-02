package bank.fx.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.ThreadLocalRandom;

import bank.fx.dto.Currency;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.fx.dao.ExchangeHistoryDAO;
import bank.fx.dao.ExchangeRateDAO;
import bank.fx.dao.ForeignAccountDAO;
import bank.fx.dto.ExchangeHistoryDTO;
import bank.fx.dto.ExchangeRateDTO;
import bank.fx.dto.ForeignAccountDTO;
import bank.account.dao.AccountDAO;
import bank.account.dto.AccountDTO;
import bank.account.dto.AccountType;
import bank.common.util.PasswordUtil;
import bank.account.service.AccountService;
import bank.fx.dto.ExchangeType;
import bank.fx.job.ExchangeJob;
import bank.common.util.MoneyUtil;
import bank.account.dto.TransactionDTO;
import bank.account.dto.TxType;
import bank.account.service.MoneyService;
import bank.account.dto.AccountStatus;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;

// 성현작성
public class FxService {
	
	public static final double MAX_CHANGE_PERCENT = 0.3;                       // 한 번에 최대 ±0.3% 변동
	private static final BigDecimal LIMIT_PERCENT = new BigDecimal("10");     // 기준 환율 ±10% 밖으로는 안 나감
	private static final BigDecimal MAX_FOREIGN_AMOUNT = new BigDecimal("1000000");   // 한 번에 환전할 수 있는 외화 최대 금액
	private final ExchangeRateDAO rateDAO = new ExchangeRateDAO();
	private final ForeignAccountDAO foreignDAO = new ForeignAccountDAO();
	private final ExchangeHistoryDAO historyDAO = new ExchangeHistoryDAO();
	private final AccountDAO accountDAO = new AccountDAO();
	private final AccountService accountService = new AccountService();
	private final MoneyService moneyService = new MoneyService();
	
	// 통화별 현재 환율 + 직전 환율 (전광판, 시세 데몬이 아직 안 돌았으면 빈 목록)
	public List<ExchangeRateDTO> getRates() {
		try (Connection conn = DBUtil.getConnection()) {
			return rateDAO.findLatestAll(conn);
		} catch (SQLException e) {
			throw new BankException("환율 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 내 외화 계좌 목록 + 통화별 잔액
	public List<ForeignAccountDTO> getForeignAccounts(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return foreignDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("외화 계좌 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 내 환전 내역 (최신순)
	public List<ExchangeHistoryDTO> getHistories(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return historyDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("환전 내역 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 처리 중인 환전 번호들 (서버 시작 시 처리 스레드 다시 시작)
	public List<Long> getProcessingIds() {
		try (Connection conn = DBUtil.getConnection()) {
			return historyDAO.findProcessingIds(conn);
		} catch (SQLException e) {
			throw new BankException("처리 중인 환전 조회 중 오류가 발생했습니다.", e);
		}
	}
	
	// 외화 계좌 개설 (1인 1계좌) -> ACCOUNT 행 + 외화 잔액 행을 한 번에, 개설된 계좌 반환
	public AccountDTO openForeignAccount(String memberId, String pin, String pin2) {
		PasswordUtil.checkPin(pin);
		if (!pin.equals(pin2)) {
			throw new BankException("계좌 비밀번호 확인이 일치하지 않습니다.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);   // ACCOUNT + FOREIGN_ACCOUNT_INFO 를 한 번에

			try {
				// 외화 계좌 하나에 4개 통화를 모두 담음 -> 두 번째 개설은 막음
				if (!foreignDAO.findByMember(conn, memberId).isEmpty()) {
					throw new BankException("이미 외화 계좌가 있습니다. 하나의 외화 계좌로 모든 통화를 거래할 수 있습니다.");
				}

				AccountDTO dto = new AccountDTO();
				dto.setMemberId(memberId);
				dto.setAccountPw(PasswordUtil.sha256(pin));
				dto.setAccountType(AccountType.FOREIGN);

				long accountId = accountDAO.insert(conn, dto);
				foreignDAO.insert(conn, accountId);
				conn.commit();
				AccountDTO opened = accountDAO.findById(conn, accountId);
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.FX, "외화 계좌 " + opened.getAccountNumber() + "이(가) 개설되었습니다.", "/fx");
				return opened;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("외화 계좌 개설 중 오류가 발생했습니다.", e);
		}
	}
	
	// 외화 계좌 해지 (비밀번호 확인 + 외화 잔액 0 + 처리 중인 환전 없음) -> 외화 잔액 행 해지 표시 + 계좌 CLOSED
	public void closeForeignAccount(String memberId, long accountId, String pin) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				// 계좌 비밀번호 확인 (틀리면 실패 횟수 commit 후 예외, 해지·잠긴 계좌도 여기서 막힘)
				AccountDTO account = accountService.verifyPin(conn, memberId, accountId, pin);
				if (account.getAccountType() != AccountType.FOREIGN) {
					throw new BankException("외화 계좌가 아닙니다. 원화 계좌는 계좌 조회 화면에서 해지해주세요.");
				}

				// 외화 잔액 행 잠금 (처리 스레드도 이 행을 잠금 -> 해지와 환전 처리가 동시에 진행되지 않음)
				ForeignAccountDTO foreign = foreignDAO.findByIdForUpdate(conn, accountId);
				if (foreign == null || foreign.isDeleted()) {
					throw new BankException("이미 해지된 외화 계좌입니다.");
				}

				// 남은 외화가 있으면 해지 불가 (어떤 통화가 얼마 남았는지 안내)
				StringBuilder left = new StringBuilder();
				for (Currency currency : Currency.values()) {
					BigDecimal amount = foreign.getAmount(currency);
					if (amount.signum() > 0) {
						if (left.length() > 0) left.append(", ");
						left.append(currency.name()).append(" ").append(amount.toPlainString());
					}
				}
				if (left.length() > 0) {
					throw new BankException("남아 있는 외화가 있어 해지할 수 없습니다. 먼저 원화로 바꿔주세요. (" + left + ")");
				}

				if (historyDAO.existsProcessing(conn, accountId)) {
					throw new BankException("처리 중인 환전이 있어 해지할 수 없습니다. 잠시 후 다시 시도해주세요.");
				}

				foreignDAO.delete(conn, accountId);
				accountDAO.closeCards(conn, accountId);
				accountDAO.updateStatus(conn, accountId, AccountStatus.CLOSED);
				conn.commit();
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.FX, "외화 계좌 " + account.getAccountNumber() + "이(가) 해지되었습니다.", "/fx");

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("외화 계좌 해지 중 오류가 발생했습니다.", e);
		}
	}
	
	// 환전 신청 (비밀번호 확인 + 신청 순간 환율로 금액 확정) -> 처리 중으로 기록 후 처리 스레드 시작, 환전 내역 번호 반환
	public long requestExchange(String memberId, long accountId, String pin,
			String currencyText, String typeText, String amountText) {
		Currency currency = parseCurrency(currencyText);
		ExchangeType type = parseType(typeText);
		BigDecimal foreignAmount = parseForeign(amountText);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				// 원화 계좌 : 비밀번호 확인 (틀리면 실패 횟수 commit 후 예외) + 원화 계좌인지
				AccountDTO won = accountService.verifyPin(conn, memberId, accountId, pin);
				if (!won.isWonAccount()) {
					throw new BankException("입출금·저축 계좌로만 환전할 수 있습니다.");
				}

				// 외화 계좌 (1인 1계좌)
				List<ForeignAccountDTO> foreigns = foreignDAO.findByMember(conn, memberId);
				if (foreigns.isEmpty()) {
					throw new BankException("외화 계좌를 먼저 개설해주세요.");
				}
				ForeignAccountDTO foreign = foreigns.get(0);

				// 신청 순간의 최신 환율로 고정
				ExchangeRateDTO rate = rateDAO.findLatest(conn, currency);
				if (rate == null) {
					throw new BankException("환율 정보가 아직 없습니다. 잠시 후 다시 시도해주세요.");
				}
				BigDecimal krwAmount = toKrw(foreignAmount, rate.getExchangeRate(), type);
				if (krwAmount.signum() <= 0) {
					throw new BankException("환전 금액이 너무 작습니다.");
				}

				// 잔액 미리 확인 (처리 스레드에서 한 번 더 확인)
				if (type == ExchangeType.BUY && won.getBalance().compareTo(krwAmount) < 0) {
					throw new BankException("원화 잔액이 부족합니다. (필요 금액: " + MoneyUtil.won(krwAmount)
							+ " / 현재 잔액: " + MoneyUtil.won(won.getBalance()) + ")");
				}
				if (type == ExchangeType.SELL && foreign.getAmount(currency).compareTo(foreignAmount) < 0) {
					throw new BankException("보유 " + currency.name() + "가 부족합니다. (보유: "
							+ foreign.getAmount(currency).toPlainString() + " " + currency.name() + ")");
				}

				ExchangeHistoryDTO dto = new ExchangeHistoryDTO();
				dto.setMemberId(memberId);
				dto.setAccountId(won.getAccountId());
				dto.setExchangeRate(rate.getExchangeRate());
				dto.setKrwAmount(krwAmount);
				dto.setExchangeAmount(foreignAmount);
				dto.setCurrency(currency);
				dto.setForeignAccountId(foreign.getAccountId());
				dto.setExchangeType(type);

				long historyId = historyDAO.insert(conn, dto);
				conn.commit();

				// commit 후에 처리 스레드 시작 (rollback된 신청이 처리되지 않게)
				ExchangeJob.start(historyId);
				return historyId;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("환전 신청 중 오류가 발생했습니다.", e);
		}
	}
	
	// 환전 처리 (처리 스레드가 몇 초 뒤 호출) -> 원화·외화 금액 이동 후 완료, 처리했으면 true
	public boolean processExchange(long exchangeHistoryId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				ExchangeHistoryDTO h = historyDAO.findByIdForUpdate(conn, exchangeHistoryId);
				// 이미 완료·실패된 환전 -> 아무것도 안 함 (서버 재시작 복구와 겹쳐도 한 번만 처리)
				if (h == null || !h.isProcessing()) {
					conn.commit();
					return false;
				}

				// 잠금 순서 : 환전 내역 -> 외화 잔액 -> 원화 계좌 (MoneyService)
				ForeignAccountDTO foreign = foreignDAO.findByIdForUpdate(conn, h.getForeignAccountId());
				if (foreign == null || foreign.isDeleted()) {
					throw new BankException("외화 계좌가 해지되어 환전할 수 없습니다.");
				}

				Currency currency = h.getCurrency();
				BigDecimal held = foreign.getAmount(currency);         // 지금 보유 외화
				BigDecimal amount = h.getExchangeAmount();             // 이번 외화 금액
				String sourceKey = "FX:" + exchangeHistoryId;          // 같은 환전 두 번 처리 방지
				String desc = currency.name() + " " + amount.toPlainString();

				if (h.getExchangeType() == ExchangeType.BUY) {
					// 사기 : 원화 출금 -> 외화 증가
					moneyService.withdraw(conn, fxTx(h.getAccountId(), TxType.FX_BUY, h.getKrwAmount(), "외화 매수 " + desc, sourceKey));
					foreignDAO.updateAmount(conn, foreign.getAccountId(), currency, held.add(amount));
				} else {
					// 팔기 : 외화 감소 -> 원화 입금
					if (held.compareTo(amount) < 0) {
						throw new BankException("보유 " + currency.name() + "가 부족합니다. (보유: " + held.toPlainString() + ")");
					}
					foreignDAO.updateAmount(conn, foreign.getAccountId(), currency, held.subtract(amount));
					moneyService.deposit(conn, fxTx(h.getAccountId(), TxType.FX_SELL, h.getKrwAmount(), "외화 매도 " + desc, sourceKey));
				}

				historyDAO.complete(conn, exchangeHistoryId);
				conn.commit();
				// 현호작성, 알림코드
				Notifier.sendToAccountOwner(h.getAccountId(), NotiType.FX, "환전 완료: " + desc + " " + h.getExchangeType().getLabel()
						+ " (" + MoneyUtil.won(h.getKrwAmount()) + ")", "/fx?tab=history");
				return true;

			} catch (BankException e) {
				// 잔액 부족 등 -> 금액 이동은 취소하고 실패 기록만 따로 저장
				DBUtil.rollback(conn);
				historyDAO.fail(conn, exchangeHistoryId, cut(e.getMessage()));
				ExchangeHistoryDTO failed = historyDAO.findByIdForUpdate(conn, exchangeHistoryId);
				conn.commit();
				// 현호작성, 알림코드
				if (failed != null) {
					Notifier.sendToAccountOwner(failed.getAccountId(), NotiType.FX, "환전 실패: " + e.getMessage(), "/fx?tab=history");
				}
				return false;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("환전 처리 중 오류가 발생했습니다.", e);
		}
	}
	
	// 시세 변동 (데몬이 몇 초마다 호출) -> 통화별로 조금씩 올리거나 내려서 새 행 기록
	public void changeRates() {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);   // 통화 4개를 한 번에 (전광판에 일부만 바뀌어 보이지 않게)

			try {
				for (Currency currency : Currency.values()) {
					ExchangeRateDTO latest = rateDAO.findLatest(conn, currency);

					// 처음이면 기준 환율 그대로 기록 (다음 회차부터 변동)
					BigDecimal next = (latest == null)
							? currency.getBaseRate()
							: nextRate(currency, latest.getExchangeRate());

					rateDAO.insert(conn, currency, next);
				}
				conn.commit();

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("환율 변동 처리 중 오류가 발생했습니다.", e);
		}
	}
	
	// 다음 환율 = 현재 환율 ± 무작위 (최대 0.3%), 기준 환율 ±10% 범위 안으로 맞춤
	private BigDecimal nextRate(Currency currency, BigDecimal now) {
		double percent = ThreadLocalRandom.current().nextDouble(-MAX_CHANGE_PERCENT, MAX_CHANGE_PERCENT);

		BigDecimal change = now.multiply(BigDecimal.valueOf(percent))
				.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
		BigDecimal next = now.add(change);

		// 범위 : 기준 × 0.9 ~ 기준 × 1.1
		BigDecimal base = currency.getBaseRate();
		BigDecimal gap = base.multiply(LIMIT_PERCENT).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
		BigDecimal min = base.subtract(gap);
		BigDecimal max = base.add(gap);

		if (next.compareTo(min) < 0) next = min;
		if (next.compareTo(max) > 0) next = max;

		// DB NUMBER(10,4)에 맞춰 소수 4자리
		return next.setScale(4, RoundingMode.HALF_UP);
	}
	
	// 원화 금액 = 외화 금액 × 환율 (살 때 원 미만 올림, 팔 때 원 미만 버림)
	private BigDecimal toKrw(BigDecimal foreignAmount, BigDecimal rate, ExchangeType type) {
		RoundingMode mode = (type == ExchangeType.BUY) ? RoundingMode.UP : RoundingMode.DOWN;
		return foreignAmount.multiply(rate).setScale(0, mode);
	}

	// 화면 값 -> 통화
	private Currency parseCurrency(String value) {
		try {
			return Currency.valueOf(value);
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new BankException("통화를 선택해주세요.");
		}
	}

	// 화면 값 -> 환전 방향
	private ExchangeType parseType(String value) {
		try {
			return ExchangeType.valueOf(value);
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new BankException("사기 / 팔기를 선택해주세요.");
		}
	}

	// 화면 값 -> 외화 금액 (소수 2자리까지, 0보다 크고 최대 금액 이하)
	private BigDecimal parseForeign(String text) {
		if (text == null || text.isBlank()) {
			throw new BankException("환전할 외화 금액을 입력해주세요.");
		}
		String clean = text.replace(",", "").trim();
		if (!clean.matches("\\d+(\\.\\d{1,2})?")) {
			throw new BankException("외화 금액은 숫자로, 소수 둘째 자리까지 입력해주세요.");
		}
		BigDecimal value = new BigDecimal(clean);
		if (value.signum() <= 0) {
			throw new BankException("외화 금액은 0보다 커야 합니다.");
		}
		if (value.compareTo(MAX_FOREIGN_AMOUNT) > 0) {
			throw new BankException("한 번에 환전할 수 있는 금액은 " + MoneyUtil.num(MAX_FOREIGN_AMOUNT) + " 이하입니다.");
		}
		return value.setScale(2);
	}
	
	// 환전 처리 스레드가 만드는 거래 (중복 방지 키 포함)
	private TransactionDTO fxTx(long accountId, TxType type, BigDecimal amount, String description, String sourceKey) {
		TransactionDTO tx = new TransactionDTO(accountId, type, amount, description);
		tx.setSourceKey(sourceKey);
		return tx;
	}

	// 실패 이유는 DB 200자 안에 (FAIL_REASON VARCHAR2(200 CHAR))
	private String cut(String message) {
		if (message == null) return null;
		return message.length() > 200 ? message.substring(0, 200) : message;
	}
}