package bank.sub.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;

import bank.sub.job.SubDrawJob;
import bank.account.dto.TransactionDTO;
import bank.account.dto.TxType;
import bank.account.service.MoneyService;
import bank.common.scheduler.TimeConfig;
import bank.account.dao.AccountDAO;
import bank.account.dto.AccountDTO;
import bank.account.dto.AccountType;
import bank.account.service.AccountService;
import bank.common.util.MoneyUtil;
import bank.common.util.PasswordUtil;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.sub.dao.SubDrawDAO;
import bank.sub.dao.SubPaymentDAO;
import bank.sub.dao.SubPrizeDAO;
import bank.sub.dao.SubscriptionDAO;
import bank.sub.dto.SubDrawDTO;
import bank.sub.dto.SubPaymentDTO;
import bank.sub.dto.SubPrizeDTO;
import bank.sub.dto.SubscriptionDTO;
import bank.account.dto.AccountStatus;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;

// 성현작성
public class SubService {
	
	private static final BigDecimal MIN_MONTHLY = new BigDecimal("20000");      // 월 납입액 최소 2만 원
	private static final BigDecimal MAX_MONTHLY = new BigDecimal("500000");     // 최대 50만 원
	private static final BigDecimal MONTHLY_UNIT = new BigDecimal("10000");     // 만 원 단위
	public static final BigDecimal INTEREST_RATE = new BigDecimal("2.00");      // 청약 연 이율 2.0%
	private static final int MIN_DRAW_SECONDS = 10;      // 발표 시각은 지금부터 10초 뒤부터 (시연용)
	private static final int MAX_WINNER_COUNT = 999;     // WINNER_COUNT NUMBER(3)
	private final SubscriptionDAO subDAO = new SubscriptionDAO();
	private final SubPaymentDAO paymentDAO = new SubPaymentDAO();
	private final SubDrawDAO drawDAO = new SubDrawDAO();
	private final SubPrizeDAO prizeDAO = new SubPrizeDAO();
	private final AccountDAO accountDAO = new AccountDAO();
	private final AccountService accountService = new AccountService();
	private final MoneyService moneyService = new MoneyService();

	// 내 청약 계좌 + 누적 납입액 (없으면 null -> 화면에서 개설 안내)
	public SubscriptionDTO getMySubscription(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return subDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("청약 계좌 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 내 청약 납입 내역 (청약 계좌가 없으면 빈 목록)
	public List<SubPaymentDTO> getPayments(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			SubscriptionDTO sub = subDAO.findByMember(conn, memberId);
			if (sub == null) {
				return new ArrayList<>();
			}
			return paymentDAO.findBySubAccount(conn, sub.getSubAccountId());
		} catch (SQLException e) {
			throw new BankException("청약 납입 내역 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 내 추첨 결과 (당첨·낙첨 모두)
	public List<SubPrizeDTO> getMyPrizes(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return prizeDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("청약 추첨 결과 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 전체 회차 (최신순, 회원 화면·관리자 화면 공용)
	public List<SubDrawDTO> getDraws() {
		try (Connection conn = DBUtil.getConnection()) {
			return drawDAO.findAll(conn);
		} catch (SQLException e) {
			throw new BankException("청약 회차 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 회차 1개의 추첨 결과 (관리자 화면에서만 호출)
	public List<SubPrizeDTO> getDrawResults(long drawId) {
		try (Connection conn = DBUtil.getConnection()) {
			return prizeDAO.findByDraw(conn, drawId);
		} catch (SQLException e) {
			throw new BankException("회차 추첨 결과 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 발표 대기 중인 회차 (서버 시작 시 추첨 스케줄러에 다시 등록)
	public List<SubDrawDTO> getWaitingDraws() {
		try (Connection conn = DBUtil.getConnection()) {
			return drawDAO.findWaiting(conn);
		} catch (SQLException e) {
			throw new BankException("발표 대기 회차 조회 중 오류가 발생했습니다.", e);
		}
	}
	
	// 청약 통장 개설 (1인 1계좌) -> ACCOUNT 행 + 청약 행을 한 번에, 개설된 계좌 반환
	public AccountDTO open(String memberId, String pin, String pin2, String monthlyText,
			long autoPayAccountId, String autoPayPin) {
		// 새 청약 계좌 비밀번호
		PasswordUtil.checkPin(pin);
		if (!pin.equals(pin2)) {
			throw new BankException("청약 계좌 비밀번호 확인이 일치하지 않습니다.");
		}
		BigDecimal monthly = MoneyUtil.parseWon(monthlyText);
		validateMonthly(monthly);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);   // ACCOUNT + SUBSCRIPTION 을 한 번에

			try {
				// 자동 납입 계좌 : 비밀번호 확인 (틀리면 실패 횟수 commit 후 예외) + 원화 계좌인지
				AccountDTO autoPay = accountService.verifyPin(conn, memberId, autoPayAccountId, autoPayPin);
				if (!autoPay.isWonAccount()) {
					throw new BankException("입출금·저축 계좌만 자동 납입 계좌로 쓸 수 있습니다.");
				}

				if (subDAO.findByMember(conn, memberId) != null) {
					throw new BankException("이미 청약 통장이 있습니다. 청약 통장은 1인 1계좌만 가능합니다.");
				}

				AccountDTO dto = new AccountDTO();
				dto.setMemberId(memberId);
				dto.setAccountPw(PasswordUtil.sha256(pin));
				dto.setAccountType(AccountType.SUBSCRIPTION);

				long subAccountId = accountDAO.insert(conn, dto);
				subDAO.insert(conn, subAccountId, autoPay.getAccountId(), monthly);
				conn.commit();
				AccountDTO opened = accountDAO.findById(conn, subAccountId);
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.SUB, "청약 통장 " + opened.getAccountNumber() + "이(가) 개설되었습니다. 매달 "
						+ MoneyUtil.won(monthly) + "이 자동 납입됩니다.", "/sub");
				return opened;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("청약 통장 개설 중 오류가 발생했습니다.", e);
		}
	}
	
	// 자동 납입 차례가 된 청약 전부 처리 (납입 스케줄러가 몇 초마다 호출) -> 납입한 건수 반환
	public int runDuePayments() {
		List<Long> ids;
		try (Connection conn = DBUtil.getConnection()) {
			ids = subDAO.findAutoPayIds(conn);
		} catch (SQLException e) {
			throw new BankException("자동 납입 대상 조회 중 오류가 발생했습니다.", e);
		}

		// 하나가 실패해도 나머지는 계속
		int count = 0;
		for (long subAccountId : ids) {
			if (payMonthly(subAccountId)) {
				count++;
			}
		}
		return count;
	}

	// 청약 1건 이번 회차 납입 + 이자 -> 납입했으면 true (이미 냈거나 아직 차례 전이면 false)
	public boolean payMonthly(long subAccountId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				SubscriptionDTO sub = subDAO.findByIdForUpdate(conn, subAccountId);
				if (sub == null || sub.isDeleted() || sub.getAutoPayAccountId() == null) {
					conn.commit();
					return false;
				}

				// 회차 = 개설 후 지난 개월 수 (가속 달력 1개월 = 60초, 개설 1개월 뒤가 1회차)
				long seconds = Duration.between(sub.getOpenedAt(), LocalDateTime.now()).getSeconds();
				long round = seconds / TimeConfig.MONTH_SECONDS;
				if (round < 1) {
					conn.commit();
					return false;
				}

				// 회차마다 다른 키 -> 같은 회차 두 번 납입 방지 (이번 회차를 이미 냈으면 끝)
				String sourceKey = "SUB:" + subAccountId + ":" + round;
				if (moneyService.isProcessed(conn, subAccountId, sourceKey)) {
					conn.commit();
					return false;
				}

				// 납입 : 자동 납입 계좌 -> 청약 계좌 (잔액 부족이면 MoneyService 가 예외)
				BigDecimal monthly = sub.getMonthlyPayment();
				moneyService.transfer(conn,
						subTx(sub.getAutoPayAccountId(), TxType.SUB_PAY, monthly, "청약 납입 (" + round + "회차) → " + sub.getSubAccountNumber(), sourceKey),
						subTx(subAccountId, TxType.SUB_DEPOSIT, monthly, "청약 납입 (" + round + "회차)", sourceKey));
				paymentDAO.insert(conn, sub.getMemberId(), subAccountId, monthly);

				// 이자 : 납입 후 잔액 × 연 2.0% ÷ 12 (원 미만 버림, 0원이면 생략)
				BigDecimal interest = sub.getBalance().add(monthly).multiply(INTEREST_RATE)
						.divide(BigDecimal.valueOf(1200), 0, RoundingMode.DOWN);
				if (interest.signum() > 0) {
					moneyService.deposit(conn, subTx(subAccountId, TxType.INTEREST, interest,
							"청약 이자 (" + round + "회차)", "SUB_INT:" + subAccountId + ":" + round));
				}

				conn.commit();
				return true;

			} catch (BankException e) {
				// 잔액 부족·계좌 잠김 등 -> 이번 시도는 취소, 같은 회차 안에서 다음 확인 때 다시 시도
				DBUtil.rollback(conn);
				return false;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("청약 자동 납입 처리 중 오류가 발생했습니다.", e);
		}
	}
	
	// 회차 등록 (관리자) -> 발표 대기로 기록 후 발표 시각에 추첨되게 스케줄러 등록, 회차 번호 반환
	public long registerDraw(String drawName, LocalDateTime drawDate, String minPaidText, String winnerCountText) {
		if (drawName == null || drawName.isBlank() || drawName.length() > 50) {
			throw new BankException("회차 이름을 입력해주세요. (50자 이내)");
		}
		if (drawDate == null) {
			throw new BankException("발표 시각을 입력해주세요.");
		}
		if (drawDate.isBefore(LocalDateTime.now().plusSeconds(MIN_DRAW_SECONDS))) {
			throw new BankException("발표 시각은 지금보다 " + MIN_DRAW_SECONDS + "초 이상 뒤여야 합니다.");
		}
		BigDecimal minPaid = MoneyUtil.parseWon(minPaidText);
		int winnerCount = parseWinnerCount(winnerCountText);

		SubDrawDTO dto = new SubDrawDTO();
		dto.setDrawName(drawName.trim());
		dto.setDrawDate(drawDate);
		dto.setMinPaid(minPaid);
		dto.setWinnerCount(winnerCount);

		long drawId;
		try (Connection conn = DBUtil.getConnection()) {
			drawId = drawDAO.insert(conn, dto);
		} catch (SQLException e) {
			throw new BankException("청약 회차 등록 중 오류가 발생했습니다.", e);
		}

		// 저장된 뒤에 스케줄러 등록 (저장이 실패한 회차가 추첨되지 않게)
		SubDrawJob.schedule(drawId, drawDate);
		return drawId;
	}

	// 회차 취소 (관리자, 발표 전만)
	public void cancelDraw(long drawId) {
		try (Connection conn = DBUtil.getConnection()) {
			if (drawDAO.cancel(conn, drawId) == 0) {
				throw new BankException("취소할 수 없는 회차입니다. (이미 발표되었거나 취소된 회차)");
			}
		} catch (SQLException e) {
			throw new BankException("청약 회차 취소 중 오류가 발생했습니다.", e);
		}
	}

	// 당첨 추첨 (발표 시각에 스케줄러가 호출) -> 후보 전원 결과 기록 + 발표 완료, 당첨자 수 반환
	public int draw(long drawId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				SubDrawDTO d = drawDAO.findByIdForUpdate(conn, drawId);
				// 취소됐거나 이미 발표된 회차 -> 아무것도 안 함
				if (d == null || !d.isWaiting()) {
					conn.commit();
					return 0;
				}

				// 후보 = 해지 안 된 청약 중 누적 납입액이 자격 이상 -> 무작위로 섞어서 앞에서부터 당첨
				List<SubscriptionDTO> candidates = subDAO.findCandidates(conn, d.getMinPaid());
				Collections.shuffle(candidates);
				int winners = Math.min(d.getWinnerCount(), candidates.size());

				for (int i = 0; i < candidates.size(); i++) {
					SubscriptionDTO c = candidates.get(i);
					prizeDAO.insert(conn, drawId, c.getMemberId(), c.getSubAccountId(), d.getMinPaid(), i < winners);
				}
				drawDAO.complete(conn, drawId);
				conn.commit();
				// 현호작성, 알림코드
				for (int i = 0; i < candidates.size(); i++) {
					String title = "청약 " + drawId + "회차(" + d.getDrawName() + ")";
					Notifier.send(candidates.get(i).getMemberId(), NotiType.SUB,
							(i < winners) ? title + " 당첨을 축하합니다!" : title + " 결과 : 낙첨", "/sub");
				}
				return winners;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("청약 추첨 중 오류가 발생했습니다.", e);
		}
	}
	
	// 청약 해지 (청약 계좌 비밀번호 확인 + 잔액 전부 원화 계좌로 환급) -> 청약 해지 표시 + 계좌 CLOSED, 환급액 반환
	public BigDecimal close(String memberId, long subAccountId, String pin, long refundAccountId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				// 잠금 순서 : 청약 행 -> 계좌 행 (자동 납입과 같은 순서 -> 교착상태 방지)
				SubscriptionDTO sub = subDAO.findByIdForUpdate(conn, subAccountId);
				if (sub == null || sub.isDeleted() || !sub.getMemberId().equals(memberId)) {
					throw new BankException("본인 청약 통장이 아니거나 이미 해지된 청약 통장입니다.");
				}

				// 청약 계좌 비밀번호 확인 (틀리면 실패 횟수 commit 후 예외)
				AccountDTO subAccount = accountService.verifyPin(conn, memberId, subAccountId, pin);

				// 환급받을 계좌 : 본인 정상 원화 계좌
				AccountDTO refund = accountService.owned(conn, memberId, refundAccountId);
				if (!refund.isActive() || !refund.isWonAccount()) {
					throw new BankException("환급받을 계좌는 정상 상태의 입출금·저축 계좌여야 합니다.");
				}

				// 잔액(납입금 + 이자) 전부 환급 (0원이면 이체 없이 해지만)
				BigDecimal balance = subAccount.getBalance();
				if (balance.signum() > 0) {
					moneyService.transfer(conn,
							new TransactionDTO(subAccountId, TxType.TRANSFER_OUT, balance, "청약 해지 환급 → " + refund.getAccountNumber()),
							new TransactionDTO(refundAccountId, TxType.TRANSFER_IN, balance, "청약 해지 환급 ← " + subAccount.getAccountNumber()));
				}

				subDAO.delete(conn, subAccountId);
				accountDAO.closeCards(conn, subAccountId);
				accountDAO.updateStatus(conn, subAccountId, AccountStatus.CLOSED);
				conn.commit();
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.SUB, (balance.signum() > 0)
						? "청약 통장이 해지되어 " + MoneyUtil.won(balance) + "이 " + refund.getAccountNumber() + "(으)로 환급되었습니다."
						: "청약 통장이 해지되었습니다.", "/sub");
				return balance;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("청약 통장 해지 중 오류가 발생했습니다.", e);
		}
	}
	
	// 월 납입액 규칙 (2만 ~ 50만 원, 만 원 단위)
	private void validateMonthly(BigDecimal monthly) {
		if (monthly.compareTo(MIN_MONTHLY) < 0 || monthly.compareTo(MAX_MONTHLY) > 0) {
			throw new BankException("월 납입액은 " + MoneyUtil.won(MIN_MONTHLY) + " ~ " + MoneyUtil.won(MAX_MONTHLY) + " 사이로 입력해주세요.");
		}
		if (monthly.remainder(MONTHLY_UNIT).signum() != 0) {
			throw new BankException("월 납입액은 만 원 단위로 입력해주세요.");
		}
	}
	
	// 스케줄러가 만드는 거래 (중복 방지 키 포함)
	private TransactionDTO subTx(long accountId, TxType type, BigDecimal amount, String description, String sourceKey) {
		TransactionDTO tx = new TransactionDTO(accountId, type, amount, description);
		tx.setSourceKey(sourceKey);
		return tx;
	}
	
	// 화면 값 -> 당첨자 수 (1 ~ 999)
	private int parseWinnerCount(String text) {
		if (text == null || !text.trim().matches("\\d{1,3}")) {
			throw new BankException("당첨자 수는 1 ~ " + MAX_WINNER_COUNT + " 사이 숫자로 입력해주세요.");
		}
		int count = Integer.parseInt(text.trim());
		if (count < 1) {
			throw new BankException("당첨자 수는 1명 이상이어야 합니다.");
		}
		return count;
	}
}