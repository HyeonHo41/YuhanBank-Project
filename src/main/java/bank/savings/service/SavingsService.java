package bank.savings.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.logging.Logger;

import bank.account.dto.AccountDTO;
import bank.account.dto.TransactionDTO;
import bank.account.dto.TxType;
import bank.account.service.AccountService;
import bank.account.service.MoneyService;
import bank.common.exception.BankException;
import bank.common.scheduler.TimeConfig;
import bank.common.util.DBUtil;
import bank.common.util.MoneyUtil;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;
import bank.savings.dao.SavingsDAO;
import bank.savings.dao.TermDepositDAO;
import bank.savings.dto.DepositInterestDTO;
import bank.savings.dto.ProductStatus;
import bank.savings.dto.SavingsDTO;
import bank.savings.dto.SavingsHistoryType;
import bank.savings.dto.TermDepositDTO;

// 현호작성
public class SavingsService {

	private static final Logger LOG = Logger.getLogger(SavingsService.class.getName());

	// 상품 조건 상수선언
	public static final BigDecimal SAVINGS_RATE = new BigDecimal("3.50");   // 적금 연 이율 %
	public static final BigDecimal DEPOSIT_RATE = new BigDecimal("3.00");   // 예금 연 이율 %
	private static final BigDecimal MIN_MONTHLY = new BigDecimal("10000");
	private static final BigDecimal MAX_MONTHLY = new BigDecimal("1000000");
	private static final BigDecimal MIN_PRINCIPAL = new BigDecimal("100000");

	private final SavingsDAO savingsDAO = new SavingsDAO();
	private final TermDepositDAO depositDAO = new TermDepositDAO();
	private final AccountService accountService = new AccountService();
	private final MoneyService moneyService = new MoneyService();

	// 적금 가입 (1회차는 가입과 동시에 납입) -> 적금 번호 반환
	public long joinSavings(String memberId, long accountId, String pin, String name, String monthlyText, String monthsText) {
		BigDecimal monthly = MoneyUtil.parseWon(monthlyText);
		if (monthly.compareTo(MIN_MONTHLY) < 0 || monthly.compareTo(MAX_MONTHLY) > 0) {
			throw new BankException("월 납입액은 1만원 ~ 100만원 사이로 입력해주세요.");
		}
		int months = parseMonths(monthsText);
		String title = (name == null || name.isBlank()) ? "YB 자유적금" : name.trim();
		if (title.length() > 16) {
			throw new BankException("적금 이름은 16자 이내로 입력해주세요.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);   // 적금 생성 + 1회차 납입을 한 번에

			try {
				verifyWonAccount(conn, memberId, accountId, pin);

				// DATE 컬럼은 초까지만 저장 -> 나노초를 버려야 계산이 딱 맞음
				LocalDateTime now = LocalDateTime.now().withNano(0);

				SavingsDTO dto = new SavingsDTO();
				dto.setAccountId(accountId);
				dto.setSavingsName(title);
				dto.setMonthlyPayment(monthly);
				dto.setInterestRate(SAVINGS_RATE);
				dto.setStartDate(now);
				dto.setMaturityDate(TimeConfig.plusMonths(now, months));
				dto.setNextPaymentAt(TimeConfig.plusMonths(now, 1));

				long savingsId = savingsDAO.insert(conn, dto);
				payRound(conn, savingsId, accountId, monthly, 1);
				conn.commit();
				Notifier.send(memberId, NotiType.MONEY, "적금 '" + title + "' 가입 완료. 매월 " + MoneyUtil.won(monthly)
						+ " 자동 납입, " + months + "개월 후 만기", "/savings");
				return savingsId;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("적금 가입 중 오류가 발생했습니다.", e);
		}
	}

	// 적금 중도 해지 -> 납입 원금만 돌려줌 (이자 없음), 돌려준 금액 반환
	public BigDecimal cancelSavings(String memberId, long savingsId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				SavingsDTO s = savingsDAO.findOwnedForUpdate(conn, savingsId, memberId);
				if (s == null) {
					throw new BankException("본인 적금이 아니거나 존재하지 않는 적금입니다.");
				}
				if (!s.isActive()) {
					throw new BankException("진행 중인 적금만 해지할 수 있습니다.");
				}

				BigDecimal total = savingsDAO.sumPayments(conn, savingsId);
				if (total.signum() > 0) {
					moneyService.deposit(conn, moneyTx(s.getAccountId(), TxType.SAVINGS_MATURITY, total,
							"적금 중도 해지 (이자 없음)", "SAV:" + savingsId + ":END"));
					savingsDAO.insertHistory(conn, savingsId, total, SavingsHistoryType.MATURITY, "END");
				}
				savingsDAO.finish(conn, savingsId, ProductStatus.CANCELLED);
				conn.commit();
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.MONEY, "적금 '" + s.getSavingsName() + "'을(를) 중도 해지했습니다. 납입 원금 "
						+ MoneyUtil.won(total) + "이 입금되었습니다. (이자 없음)", "/savings");
				return total;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("적금 해지 중 오류가 발생했습니다.", e);
		}
	}

	// 내 적금 목록
	public List<SavingsDTO> getSavings(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return savingsDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("적금 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 정기예금 가입 (원금을 한 번에 출금) -> 예금 번호 반환
	public long openDeposit(String memberId, long accountId, String pin, String principalText, String monthsText) {
		BigDecimal principal = MoneyUtil.parseWon(principalText);
		if (principal.compareTo(MIN_PRINCIPAL) < 0) {
			throw new BankException("예금은 10만원 이상부터 가입할 수 있습니다.");
		}
		int months = parseMonths(monthsText);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);   // 예금 생성 + 원금 출금을 한 번에

			try {
				verifyWonAccount(conn, memberId, accountId, pin);

				LocalDateTime now = LocalDateTime.now().withNano(0);

				TermDepositDTO dto = new TermDepositDTO();
				dto.setAccountId(accountId);
				dto.setPrincipal(principal);
				dto.setInterestRate(DEPOSIT_RATE);
				dto.setStartDate(now);
				dto.setMaturityDate(TimeConfig.plusMonths(now, months));

				long depositId = depositDAO.insert(conn, dto);
				moneyService.withdraw(conn, moneyTx(accountId, TxType.TERM_DEPOSIT_OUT, principal,
						"정기예금 가입 (" + months + "개월)", "DEP:" + depositId + ":OPEN"));
				conn.commit();
				Notifier.send(memberId, NotiType.MONEY, "정기예금 " + MoneyUtil.won(principal) + " 가입 완료. "
						+ "매월 이자가 자동 지급됩니다.", "/savings?tab=deposit");
				return depositId;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("예금 가입 중 오류가 발생했습니다.", e);
		}
	}

	// 정기예금 중도 해지 -> 원금 반환 (이미 받은 이자는 그대로), 돌려준 원금 반환
	public BigDecimal cancelDeposit(String memberId, long depositId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				TermDepositDTO d = depositDAO.findOwnedForUpdate(conn, depositId, memberId);
				if (d == null) {
					throw new BankException("본인 예금이 아니거나 존재하지 않는 예금입니다.");
				}
				if (!d.isActive()) {
					throw new BankException("진행 중인 예금만 해지할 수 있습니다.");
				}

				moneyService.deposit(conn, moneyTx(d.getAccountId(), TxType.TERM_DEPOSIT_IN, d.getPrincipal(),
						"정기예금 중도 해지 (원금)", "DEP:" + depositId + ":END"));
				depositDAO.finish(conn, depositId, ProductStatus.CANCELLED);
				conn.commit();
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.MONEY, "정기예금을 중도 해지했습니다. 원금 " + MoneyUtil.won(d.getPrincipal())
						+ "이 입금되었습니다.", "/savings?tab=deposit");
				return d.getPrincipal();

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("예금 해지 중 오류가 발생했습니다.", e);
		}
	}

	// 내 예금 목록
	public List<TermDepositDTO> getDeposits(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return depositDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("예금 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 납입 차례가 된 적금 전부 처리 (스케줄러가 몇 초마다 호출) -> 처리한 건수 반환
	public int runDueSavings() {
		List<Long> dueIds;
		try (Connection conn = DBUtil.getConnection()) {
			dueIds = savingsDAO.findDueIds(conn, LocalDateTime.now());
		} catch (SQLException e) {
			throw new BankException("적금 조회 중 오류가 발생했습니다.", e);
		}

		int count = 0;
		for (long savingsId : dueIds) {
			if (runSavings(savingsId)) {
				count++;
			}
		}
		return count;
	}

	// 적금 1건 처리 : 만기면 원금 + 이자 지급, 아니면 다음 회차 납입 -> 처리했으면 true
	public boolean runSavings(long savingsId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				SavingsDTO s = savingsDAO.findByIdForUpdate(conn, savingsId);
				LocalDateTime now = LocalDateTime.now();

				// 끝났거나 아직 시각 전 -> 아무것도 안 함
				if (s == null || !s.isActive() || s.getNextPaymentAt() == null || s.getNextPaymentAt().isAfter(now)) {
					conn.commit();
					return false;
				}

				// 만기 -> 원금 + 이자 지급
				if (!now.isBefore(s.getMaturityDate())) {
					mature(conn, s);
					conn.commit();
					Notifier.sendToAccountOwner(s.getAccountId(), NotiType.MONEY, "적금 '" + s.getSavingsName()
							+ "' 만기! 납입 원금과 이자가 지급되었습니다.", "/savings");
					return true;
				}

				// 다음 회차 납입 (가입 기간 회차까지만)
				int round = savingsDAO.countPayments(conn, savingsId) + 1;
				if (round <= s.getMonths()) {
					payRound(conn, savingsId, s.getAccountId(), s.getMonthlyPayment(), round);
				}
				savingsDAO.updateNextPayment(conn, savingsId, nextPaymentAt(s));
				conn.commit();
				return true;

			} catch (BankException e) {
				// 잔액 부족 등 -> 이번 회차는 건너뛰고 다음 달로 (만기 이자는 낸 금액 기준)
				DBUtil.rollback(conn);
				SavingsDTO s = savingsDAO.findByIdForUpdate(conn, savingsId);
				if (s != null && s.isActive()) {
					savingsDAO.updateNextPayment(conn, savingsId, nextPaymentAt(s));
				}
				conn.commit();
				if (s != null) {
					Notifier.sendToAccountOwner(s.getAccountId(), NotiType.MONEY, "적금 '" + s.getSavingsName()
							+ "' 자동 납입 실패: " + e.getMessage(), "/savings");
				}
				return false;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("적금 자동 처리 중 오류가 발생했습니다.", e);
		}
	}

	// 진행 중인 예금 전부 처리 (이자 배치, 스케줄러가 몇 초마다 호출) -> 처리한 건수 반환
	public int runDepositBatch() {
		List<Long> ids;
		try (Connection conn = DBUtil.getConnection()) {
			ids = depositDAO.findActiveIds(conn);
		} catch (SQLException e) {
			throw new BankException("예금 조회 중 오류가 발생했습니다.", e);
		}

		// 하나가 실패해도 나머지는 계속
		int count = 0;
		for (long depositId : ids) {
			try {
				if (processDeposit(depositId)) {
					count++;
				}
			} catch (BankException e) {
				LOG.warning("예금 " + depositId + " 처리 실패: " + e.getMessage());
			}
		}
		return count;
	}

	// 예금 1건 처리 : 한 달이 지났으면 이자 1회 지급, 만기면 원금 반환 -> 처리했으면 true
	public boolean processDeposit(long depositId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				TermDepositDTO d = depositDAO.findByIdForUpdate(conn, depositId);
				if (d == null || !d.isActive()) {
					conn.commit();
					return false;
				}
				LocalDateTime now = LocalDateTime.now();
				LocalDateTime maturity = d.getMaturityDate();

				// 이번 이자 기간 : 마지막으로 준 기간의 끝(없으면 가입일)부터 1개월
				LocalDateTime lastEnd = depositDAO.findLastInterestEnd(conn, depositId);
				LocalDateTime periodStart = (lastEnd == null) ? d.getStartDate() : lastEnd;
				LocalDateTime periodEnd = TimeConfig.plusMonths(periodStart, 1);

				// ① 한 달이 지났으면 이자 지급 (만기를 넘는 기간은 없음)
				if (!periodEnd.isAfter(now) && !periodEnd.isAfter(maturity)) {
					payInterest(conn, d, periodStart, periodEnd);
					conn.commit();
					return true;
				}

				// ② 만기 + 이자를 다 줬으면 원금 반환
				if (!now.isBefore(maturity)) {
					moneyService.deposit(conn, moneyTx(d.getAccountId(), TxType.TERM_DEPOSIT_IN, d.getPrincipal(),
							"정기예금 만기 원금", "DEP:" + depositId + ":END"));
					depositDAO.finish(conn, depositId, ProductStatus.COMPLETED);
					conn.commit();
					Notifier.sendToAccountOwner(d.getAccountId(), NotiType.MONEY, "정기예금 만기! 원금 "
							+ MoneyUtil.won(d.getPrincipal()) + "이 지급되었습니다.", "/savings?tab=deposit");
					return true;
				}

				conn.commit();
				return false;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("예금 자동 처리 중 오류가 발생했습니다.", e);
		}
	}

	// n회차 납입 : 계좌 출금 + 적금 내역 기록
	private void payRound(Connection conn, long savingsId, long accountId, BigDecimal monthly, int round) throws SQLException {
		String periodKey = String.format("P%02d", round);
		moneyService.withdraw(conn, moneyTx(accountId, TxType.SAVINGS_PAY, monthly,
				"적금 " + round + "회차 납입", "SAV:" + savingsId + ":" + periodKey));
		savingsDAO.insertHistory(conn, savingsId, monthly, SavingsHistoryType.PAYMENT, periodKey);
	}

	// 적금 만기 : 납입 원금 + 이자 지급 -> COMPLETED
	private void mature(Connection conn, SavingsDTO s) throws SQLException {
		long savingsId = s.getSavingsId();
		BigDecimal total = savingsDAO.sumPayments(conn, savingsId);

		// 단리 : 납입 원금 합계 × 연이율 × (개월 / 12)  -> 원 미만 버림
		BigDecimal interest = MoneyUtil.trunc(total.multiply(s.getInterestRate())
				.multiply(BigDecimal.valueOf(s.getMonths()))
				.divide(BigDecimal.valueOf(1200), 4, RoundingMode.DOWN));

		if (total.signum() > 0) {
			moneyService.deposit(conn, moneyTx(s.getAccountId(), TxType.SAVINGS_MATURITY, total,
					"적금 만기 원금", "SAV:" + savingsId + ":END"));
			savingsDAO.insertHistory(conn, savingsId, total, SavingsHistoryType.MATURITY, "END");
		}
		if (interest.signum() > 0) {
			moneyService.deposit(conn, moneyTx(s.getAccountId(), TxType.INTEREST, interest,
					"적금 만기 이자", "SAV:" + savingsId + ":INT"));
			savingsDAO.insertHistory(conn, savingsId, interest, SavingsHistoryType.INTEREST, "END");
		}
		savingsDAO.finish(conn, savingsId, ProductStatus.COMPLETED);
	}

	// 예금 이자 1개월치 지급 : 원금 × 연이율 / 12 (원 미만 버림)
	private void payInterest(Connection conn, TermDepositDTO d, LocalDateTime periodStart, LocalDateTime periodEnd)
			throws SQLException {
		BigDecimal interest = MoneyUtil.trunc(d.getPrincipal().multiply(d.getInterestRate())
				.divide(BigDecimal.valueOf(1200), 4, RoundingMode.DOWN));

		DepositInterestDTO dto = new DepositInterestDTO();
		dto.setDepositId(d.getDepositId());
		dto.setInterestAmount(interest);
		dto.setPeriodStart(periodStart);
		dto.setPeriodEnd(periodEnd);
		depositDAO.insertInterest(conn, dto);

		if (interest.signum() > 0) {
			// 기간마다 다른 키 (기간 끝 시각을 초로 바꿔 붙임)
			String sourceKey = "DEP:" + d.getDepositId() + ":" + periodEnd.atZone(ZoneId.systemDefault()).toEpochSecond();
			moneyService.deposit(conn, moneyTx(d.getAccountId(), TxType.INTEREST, interest, "정기예금 월 이자", sourceKey));
		}
	}

	// 다음 납입 시각 = +1개월 (밀렸으면 지금부터, 만기를 넘지 않게)
	private LocalDateTime nextPaymentAt(SavingsDTO s) {
		LocalDateTime next = TimeConfig.plusMonths(s.getNextPaymentAt(), 1);
		LocalDateTime now = LocalDateTime.now();
		if (next.isBefore(now)) {
			next = TimeConfig.plusMonths(now, 1);
		}
		return next.isAfter(s.getMaturityDate()) ? s.getMaturityDate() : next;
	}

	// 출금 계좌 : 비밀번호 확인 + 원화 계좌인지
	private AccountDTO verifyWonAccount(Connection conn, String memberId, long accountId, String pin) throws SQLException {
		AccountDTO account = accountService.verifyPin(conn, memberId, accountId, pin);
		if (!account.isWonAccount()) {
			throw new BankException("입출금·저축 계좌를 선택해주세요.");
		}
		return account;
	}

	// 스케줄러·상품이 만드는 거래 (중복 방지 키 포함)
	private TransactionDTO moneyTx(long accountId, TxType type, BigDecimal amount, String description, String sourceKey) {
		TransactionDTO tx = new TransactionDTO(accountId, type, amount, description);
		tx.setSourceKey(sourceKey);
		return tx;
	}

	// 가입 기간 : 3 / 6 / 12개월만
	private int parseMonths(String value) {
		if ("3".equals(value) || "6".equals(value) || "12".equals(value)) {
			return Integer.parseInt(value);
		}
		throw new BankException("기간은 3, 6, 12개월 중에서 선택해주세요.");
	}
}