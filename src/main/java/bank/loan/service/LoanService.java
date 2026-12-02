package bank.loan.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.ZoneId;

import bank.account.dao.AccountDAO;
import bank.account.dto.TransactionDTO;
import bank.account.dto.TxType;
import bank.account.service.MoneyService;
import bank.common.scheduler.TimeConfig;
import bank.account.dto.AccountDTO;
import bank.account.service.AccountService;
import bank.common.util.MoneyUtil;
import bank.loan.job.LoanReviewJob;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.loan.dao.LoanDAO;
import bank.loan.dao.LoanPaymentDAO;
import bank.loan.dto.LoanDTO;
import bank.loan.dto.LoanPaymentDTO;
import bank.loan.dto.LoanStatus;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;

// 성현작성
public class LoanService {

	private static final String NOT_MINE_MSG = "본인 대출이 아니거나 존재하지 않는 대출입니다.";
	public static final int LOAN_MONTHS = 12;                                        // 대출 기간 (12개월 고정)
	private static final BigDecimal MIN_AMOUNT = new BigDecimal("1000000");          // 최소 100만 원
	private static final BigDecimal MAX_AMOUNT = new BigDecimal("50000000");         // 최대 5,000만 원
	private static final BigDecimal AMOUNT_UNIT = new BigDecimal("10000");           // 만 원 단위
	private static final BigDecimal BASE_RATE = new BigDecimal("4.50");              // 기본 연 이율 4.5%
	private static final BigDecimal HIGH_AMOUNT = new BigDecimal("20000000");        // 이 금액을 넘으면
	private static final BigDecimal HIGH_AMOUNT_ADD = new BigDecimal("0.50");        // 이율 +0.5%
	
	private final LoanDAO loanDAO = new LoanDAO();
	private final LoanPaymentDAO paymentDAO = new LoanPaymentDAO();
	private final AccountService accountService = new AccountService();
	private final AccountDAO accountDAO = new AccountDAO();
	private final MoneyService moneyService = new MoneyService();

	// 내 대출 목록 (최신순, 심사 중이면 진행률 포함)
	public List<LoanDTO> getLoans(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			List<LoanDTO> loans = loanDAO.findByMember(conn, memberId);
			for (LoanDTO loan : loans) {
				fillProgress(loan);
			}
			return loans;
		} catch (SQLException e) {
			throw new BankException("대출 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 내 대출 1건의 이자 납부 내역 (본인 대출인지 먼저 확인)
	public List<LoanPaymentDTO> getPayments(String memberId, long loanId) {
		try (Connection conn = DBUtil.getConnection()) {
			owned(conn, memberId, loanId);
			return paymentDAO.findByLoan(conn, loanId);
		} catch (SQLException e) {
			throw new BankException("이자 납부 내역 조회 중 오류가 발생했습니다.", e);
		}
	}
	
	// 내 대출 1건의 현재 상태 + 심사 진행률 (화면 진행 바가 fetch 로 몇 초마다 호출)
	public LoanDTO getProgress(String memberId, long loanId) {
		try (Connection conn = DBUtil.getConnection()) {
			LoanDTO loan = owned(conn, memberId, loanId);
			fillProgress(loan);
			return loan;
		} catch (SQLException e) {
			throw new BankException("대출 심사 진행률 조회 중 오류가 발생했습니다.", e);
		}
	}
	
	// 심사 중인 대출 번호들 (서버 시작 시 심사 스레드 다시 시작)
	public List<Long> getWaitingIds() {
		try (Connection conn = DBUtil.getConnection()) {
			return loanDAO.findWaitingIds(conn);
		} catch (SQLException e) {
			throw new BankException("심사 중인 대출 조회 중 오류가 발생했습니다.", e);
		}
	}
	
	// 대출 신청 (비밀번호 확인 + 1인 1건) -> 심사 중으로 기록 후 심사 스레드 시작, 대출 번호 반환
	public long apply(String memberId, long accountId, String pin, String amountText) {
		BigDecimal amount = MoneyUtil.parseWon(amountText);
		validateAmount(amount);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				// 대출금 입금·이자 출금 계좌 : 비밀번호 확인 (틀리면 실패 횟수 commit 후 예외) + 원화 계좌인지
				AccountDTO account = accountService.verifyPin(conn, memberId, accountId, pin);
				if (!account.isWonAccount()) {
					throw new BankException("입출금·저축 계좌로만 대출을 신청할 수 있습니다.");
				}

				if (loanDAO.existsOngoing(conn, memberId)) {
					throw new BankException("이미 심사 중이거나 상환 중인 대출이 있습니다. 대출은 1인 1건만 가능합니다.");
				}

				LoanDTO dto = new LoanDTO();
				dto.setMemberId(memberId);
				dto.setOriginalAmount(amount);
				dto.setAccountId(account.getAccountId());
				dto.setLoanMonths(LOAN_MONTHS);

				long loanId = loanDAO.insert(conn, dto);
				conn.commit();

				// commit 후에 심사 스레드 시작 (rollback된 신청이 심사되지 않게)
				LoanReviewJob.start(loanId);
				return loanId;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("대출 신청 중 오류가 발생했습니다.", e);
		}
	}
	
	// 심사 결과 반영 (심사 스레드가 마지막 단계에서 호출) -> 승인이면 이율 확정 + 대출금 입금, 승인했으면 true
	public boolean review(long loanId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				LoanDTO loan = loanDAO.findByIdForUpdate(conn, loanId);
				// 이미 심사가 끝났거나 삭제 표시된 대출 -> 아무것도 안 함 (서버 재시작 복구와 겹쳐도 한 번만 처리)
				if (loan == null || !loan.isWaiting() || loan.isDeleted()) {
					conn.commit();
					return false;
				}

				// 거절 조건 -> BankException 으로 던지면 아래 catch 에서 거절 처리
				if (loanDAO.existsOverdue(conn, loan.getMemberId(), loanId)) {
					throw new BankException("연체 중인 다른 대출이 있어 대출이 거절되었습니다.");
				}
				AccountDTO account = accountDAO.findById(conn, loan.getAccountId());
				if (account == null || !account.isActive()) {
					throw new BankException("대출금을 받을 계좌가 잠겨 있거나 해지되어 대출이 거절되었습니다.");
				}

				// 승인 : 이율 확정 + 실행·만기·첫 이자 차감 시각 (가속 달력)
				BigDecimal rate = decideRate(loan.getOriginalAmount());
				LocalDateTime now = LocalDateTime.now();
				LocalDateTime dueDate = TimeConfig.plusMonths(now, loan.getLoanMonths());
				LocalDateTime nextInterestAt = TimeConfig.plusMonths(now, 1);

				loanDAO.approve(conn, loanId, rate, now, dueDate, nextInterestAt);

				// 대출금 입금 (같은 대출이 두 번 입금되지 않게 중복 방지 키)
				TransactionDTO tx = new TransactionDTO(loan.getAccountId(), TxType.LOAN_IN, loan.getOriginalAmount(),
						"대출금 입금 (연 " + rate.toPlainString() + "%, " + loan.getLoanMonths() + "개월)");
				tx.setSourceKey("LOAN_IN:" + loanId);
				moneyService.deposit(conn, tx);

				conn.commit();
				// 현호작성, 알림코드
				Notifier.send(loan.getMemberId(), NotiType.LOAN, "대출이 승인되어 " + MoneyUtil.won(loan.getOriginalAmount())
						+ "이 입금되었습니다. (연 " + rate.toPlainString() + "%, " + loan.getLoanMonths() + "개월)", "/loan");
				return true;

			} catch (BankException e) {
				// 거절 조건·입금 실패 -> 승인·입금은 취소하고 거절 사유만 따로 저장
				DBUtil.rollback(conn);
				loanDAO.reject(conn, loanId, cut(e.getMessage()));
				conn.commit();
				// 현호작성, 알림코드
				LoanDTO rejected = loanDAO.findById(conn, loanId);
				if (rejected != null) {
					Notifier.send(rejected.getMemberId(), NotiType.LOAN, "대출이 거절되었습니다. (" + e.getMessage() + ")", "/loan");
				}
				return false;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("대출 심사 처리 중 오류가 발생했습니다.", e);
		}
	}
	
	// 이자 차감 차례가 된 대출 전부 처리 (이자 스케줄러가 몇 초마다 호출) -> 이자를 낸 건수 반환
	public int runDueInterests() {
		List<Long> dueIds;
		try (Connection conn = DBUtil.getConnection()) {
			dueIds = loanDAO.findDueInterestIds(conn, LocalDateTime.now());
		} catch (SQLException e) {
			throw new BankException("이자 차감 대상 조회 중 오류가 발생했습니다.", e);
		}

		// 하나가 실패해도 나머지는 계속
		int count = 0;
		for (long loanId : dueIds) {
			if (chargeInterest(loanId)) {
				count++;
			}
		}
		return count;
	}

	// 대출 1건 이번 회차 처리 (이자 차감, 만기면 남은 원금 자동 상환) -> 냈으면 true, 잔액 부족이면 연체 +1
	public boolean chargeInterest(long loanId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				LoanDTO loan = loanDAO.findByIdForUpdate(conn, loanId);
				LocalDateTime scheduled = (loan == null) ? null : loan.getNextInterestAt();

				// 상환 중이 아니거나 아직 시각 전 -> 아무것도 안 함
				if (loan == null || !loan.isApproved() || loan.isDeleted()
						|| scheduled == null || scheduled.isAfter(LocalDateTime.now())) {
					conn.commit();
					return false;
				}

				// 회차마다 다른 키 (예정 시각을 초로 바꿔 붙임) -> 같은 회차 두 번 차감 방지
				long epoch = scheduled.atZone(ZoneId.systemDefault()).toEpochSecond();
				String sourceKey = "LOAN:" + loanId + ":" + epoch;
				int round = roundOf(loan, scheduled);

				// 월 이자 = 남은 원금 × 연 이율 ÷ 100 ÷ 12 (원 미만 버림)
				BigDecimal interest = loan.getRemainingAmount().multiply(loan.getInterestRate())
						.divide(BigDecimal.valueOf(1200), 0, RoundingMode.DOWN);

				if (!moneyService.isProcessed(conn, loan.getAccountId(), sourceKey)) {
					// 이자가 0원이면 출금 없이 납부 기록만 (거래내역은 0원 금액을 넣을 수 없음)
					if (interest.signum() > 0) {
						TransactionDTO tx = new TransactionDTO(loan.getAccountId(), TxType.LOAN_INTEREST, interest,
								"대출 이자 (" + round + "/" + loan.getLoanMonths() + "회차)");
						tx.setSourceKey(sourceKey);
						moneyService.withdraw(conn, tx);   // 잔액 부족이면 BankException -> 아래에서 연체 처리
					}
					paymentDAO.insert(conn, loanId, interest);
				}

				// 만기 회차 -> 남은 원금 자동 상환 후 상환 완료
				if (!scheduled.isBefore(loan.getDueDate())) {
					TransactionDTO tx = new TransactionDTO(loan.getAccountId(), TxType.LOAN_REPAY, loan.getRemainingAmount(),
							"대출 만기 자동 상환");
					tx.setSourceKey("LOAN_END:" + loanId + ":" + epoch);
					moneyService.withdraw(conn, tx);
					loanDAO.repay(conn, loanId, BigDecimal.ZERO, LoanStatus.REPAID);
					conn.commit();
					// 현호작성, 알림코드
					Notifier.send(loan.getMemberId(), NotiType.LOAN, "대출 만기 : 남은 원금 " + MoneyUtil.won(loan.getRemainingAmount())
							+ "이 자동 상환되어 대출이 끝났습니다.", "/loan");
					return true;
				}

				loanDAO.markInterest(conn, loanId, nextInterestAt(loan));
				conn.commit();
				return true;

			} catch (BankException e) {
				// 잔액 부족·계좌 잠김 등 -> 이번 회차 차감은 취소하고 연체 +1, 다음 회차로
				DBUtil.rollback(conn);
				LoanDTO loan = loanDAO.findByIdForUpdate(conn, loanId);
				if (loan != null && loan.isApproved()) {
					loanDAO.markOverdue(conn, loanId, nextInterestAt(loan));
				}
				conn.commit();
				// 현호작성, 알림코드
				if (loan != null && loan.isApproved()) {
					Notifier.send(loan.getMemberId(), NotiType.LOAN, "대출 이자 납부 실패로 연체되었습니다. (" + e.getMessage()
							+ ") 연체 " + (loan.getOverdueCount() + 1) + "회", "/loan");
				}
				return false;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("대출 이자 처리 중 오류가 발생했습니다.", e);
		}
	}
	
	// 원금 상환 (일부·전액, 대출에 연결된 원화 계좌에서 출금) -> 상환 후 남은 원금 반환 (0원이면 상환 완료)
	public BigDecimal repay(String memberId, long loanId, String pin, String amountText) {
		BigDecimal amount = MoneyUtil.parseWon(amountText);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				// 잠금 순서 : 대출 행 -> 원화 계좌 (심사·이자 차감과 같은 순서 -> 교착상태 방지)
				LoanDTO loan = loanDAO.findByIdForUpdate(conn, loanId);
				if (loan == null || loan.isDeleted() || !loan.getMemberId().equals(memberId)) {
					throw new BankException(NOT_MINE_MSG);
				}
				if (!loan.isApproved()) {
					throw new BankException("상환 중인 대출이 아닙니다. (현재 상태: " + loan.getStatus().getLabel() + ")");
				}

				BigDecimal remaining = loan.getRemainingAmount();
				if (amount.compareTo(remaining) > 0) {
					throw new BankException("남은 원금(" + MoneyUtil.won(remaining) + ")보다 많이 갚을 수 없습니다.");
				}

				// 대출 계좌 비밀번호 확인 (틀리면 실패 횟수 commit 후 예외)
				accountService.verifyPin(conn, memberId, loan.getAccountId(), pin);

				// 원금 출금 (잔액 부족이면 MoneyService 가 예외)
				moneyService.withdraw(conn, new TransactionDTO(loan.getAccountId(), TxType.LOAN_REPAY, amount, "대출 원금 상환"));

				BigDecimal left = remaining.subtract(amount);
				LoanStatus status = (left.signum() == 0) ? LoanStatus.REPAID : LoanStatus.APPROVE;
				loanDAO.repay(conn, loanId, left, status);

				conn.commit();
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.LOAN, (left.signum() == 0)
						? "대출 원금 " + MoneyUtil.won(amount) + "을 상환하여 대출 상환이 완료되었습니다."
						: "대출 원금 " + MoneyUtil.won(amount) + "을 상환했습니다. (남은 원금 " + MoneyUtil.won(left) + ")", "/loan");
				return left;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("대출 상환 중 오류가 발생했습니다.", e);
		}
	}
	
	// 본인 대출인지 확인 (없는 대출 / 남의 대출 / 삭제 표시된 대출 -> 어느 쪽인지 알려 주지 않음)
	private LoanDTO owned(Connection conn, String memberId, long loanId) throws SQLException {
		LoanDTO loan = loanDAO.findById(conn, loanId);
		if (loan == null || loan.isDeleted() || !loan.getMemberId().equals(memberId)) {
			throw new BankException(NOT_MINE_MSG);
		}
		return loan;
	}
	
	// 신청 금액 규칙 (100만 ~ 5,000만 원, 만 원 단위)
	private void validateAmount(BigDecimal amount) {
		if (amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
			throw new BankException("대출 금액은 " + MoneyUtil.won(MIN_AMOUNT) + " ~ " + MoneyUtil.won(MAX_AMOUNT) + " 사이로 입력해주세요.");
		}
		if (amount.remainder(AMOUNT_UNIT).signum() != 0) {
			throw new BankException("대출 금액은 만 원 단위로 입력해주세요.");
		}
	}
	
	// 승인 이율 (기본 4.5%, 2,000만 원 초과면 +0.5%)
	private BigDecimal decideRate(BigDecimal amount) {
		BigDecimal rate = BASE_RATE;
		if (amount.compareTo(HIGH_AMOUNT) > 0) {
			rate = rate.add(HIGH_AMOUNT_ADD);
		}
		return rate;
	}

	// 거절 사유는 DB 200자 안에 (REJECT_REASON VARCHAR2(200 CHAR))
	private String cut(String message) {
		if (message == null) return null;
		return message.length() > 200 ? message.substring(0, 200) : message;
	}
	
	// 심사 중이면 심사 스레드가 들고 있는 진행률을 채움 (DB 에 없는 화면용 값)
	private void fillProgress(LoanDTO loan) {
		if (loan.isWaiting()) {
			loan.setProgress(LoanReviewJob.getProgress(loan.getLoanId()));
		}
	}
	
	// 다음 이자 차감 시각 (서버가 오래 꺼져 있어 밀린 회차는 건너뜀)
	private LocalDateTime nextInterestAt(LoanDTO loan) {
		LocalDateTime next = TimeConfig.plusMonths(loan.getNextInterestAt(), 1);
		LocalDateTime now = LocalDateTime.now();
		return next.isBefore(now) ? TimeConfig.plusMonths(now, 1) : next;
	}

	// 이번이 몇 회차인지 (대출 실행 시각부터 몇 개월째, 가속 달력 기준)
	private int roundOf(LoanDTO loan, LocalDateTime scheduled) {
		long seconds = Duration.between(loan.getLoanDate(), scheduled).getSeconds();
		return (int) Math.max(1, Math.round((double) seconds / TimeConfig.MONTH_SECONDS));
	}
}