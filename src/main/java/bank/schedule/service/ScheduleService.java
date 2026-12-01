package bank.schedule.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import bank.account.dto.AccountDTO;
import bank.account.dto.TransactionDTO;
import bank.account.dto.TxType;
import bank.account.service.AccountService;
import bank.account.service.MoneyService;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.common.util.MoneyUtil;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;
import bank.schedule.dao.AutoTransferDAO;
import bank.schedule.dao.ReservedTransferDAO;
import bank.schedule.dto.AutoTransferDTO;
import bank.schedule.dto.ReservedTransferDTO;
import bank.schedule.dto.TransferCycle;
import bank.schedule.job.ReservedTransferJob;

// 현호작성
public class ScheduleService {

	private static final int MIN_RESERVE_SECONDS = 10;   // 예약은 지금부터 10초 뒤부터 (시연용)

	private final ReservedTransferDAO reservedDAO = new ReservedTransferDAO();
	private final AutoTransferDAO autoDAO = new AutoTransferDAO();
	private final AccountService accountService = new AccountService();
	private final MoneyService moneyService = new MoneyService();

	// 예약이체 등록 (비밀번호는 등록할 때 확인) -> 예약 번호 반환
	public long reserve(String memberId, long fromId, String pin, String toNumber, String amountText, LocalDateTime when) {
		BigDecimal amount = MoneyUtil.parseWon(amountText);
		if (when == null) {
			throw new BankException("예약 시각을 입력해주세요.");
		}
		if (when.isBefore(LocalDateTime.now().plusSeconds(MIN_RESERVE_SECONDS))) {
			throw new BankException("예약 시각은 지금보다 " + MIN_RESERVE_SECONDS + "초 이상 뒤여야 합니다.");
		}
		if (when.isAfter(LocalDateTime.now().plusYears(1))) {
			throw new BankException("예약은 1년 이내로만 가능합니다.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				// 받는 계좌부터 확인 (잘못 입력했는데 비밀번호 실패 횟수만 오르지 않게)
				AccountDTO to = checkTarget(conn, fromId, toNumber);
				AccountDTO from = verifyFrom(conn, memberId, fromId, pin);

				ReservedTransferDTO dto = new ReservedTransferDTO();
				dto.setFromAccountId(from.getAccountId());
				dto.setToAccountId(to.getAccountId());
				dto.setAmount(amount);
				dto.setReserveDate(when);

				long reserveId = reservedDAO.insert(conn, dto);
				conn.commit();

				// commit 후에 스케줄러 등록 (rollback된 예약이 실행되지 않게)
				ReservedTransferJob.schedule(reserveId, when);
				return reserveId;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("예약이체 등록 중 오류가 발생했습니다.", e);
		}
	}

	// 예약이체 취소
	public void cancelReserve(String memberId, long reserveId) {
		try (Connection conn = DBUtil.getConnection()) {
			if (reservedDAO.cancel(conn, reserveId, memberId) == 0) {
				throw new BankException("취소할 수 없는 예약입니다. (이미 실행되었거나 본인 예약이 아님)");
			}
		} catch (SQLException e) {
			throw new BankException("예약 취소 중 오류가 발생했습니다.", e);
		}
	}

	// 내 예약이체 목록
	public List<ReservedTransferDTO> getReserves(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return reservedDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("예약이체 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 자동이체 등록 (첫 실행은 한 주기 뒤) -> 자동이체 번호 반환
	public long registerAuto(String memberId, long fromId, String pin, String toNumber, String amountText,
			String cycleText, LocalDate endDate) {
		BigDecimal amount = MoneyUtil.parseWon(amountText);
		TransferCycle cycle = parseCycle(cycleText);
		if (endDate != null && endDate.isBefore(LocalDate.now())) {
			throw new BankException("종료일은 오늘 이후여야 합니다.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				// 받는 계좌부터 확인 (잘못 입력했는데 비밀번호 실패 횟수만 오르지 않게)
				AccountDTO to = checkTarget(conn, fromId, toNumber);
				AccountDTO from = verifyFrom(conn, memberId, fromId, pin);

				AutoTransferDTO dto = new AutoTransferDTO();
				dto.setFromAccountId(from.getAccountId());
				dto.setToAccountId(to.getAccountId());
				dto.setAmount(amount);
				dto.setTransferCycle(cycle);
				dto.setNextRunAt(cycle.next(LocalDateTime.now()));
				dto.setEndDate(endDate);

				long autoId = autoDAO.insert(conn, dto);
				conn.commit();
				return autoId;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("자동이체 등록 중 오류가 발생했습니다.", e);
		}
	}

	// 자동이체 해지
	public void stopAuto(String memberId, long autoTransferId) {
		try (Connection conn = DBUtil.getConnection()) {
			if (autoDAO.stop(conn, autoTransferId, memberId) == 0) {
				throw new BankException("해지할 수 없는 자동이체입니다. (이미 해지되었거나 본인 자동이체가 아님)");
			}
		} catch (SQLException e) {
			throw new BankException("자동이체 해지 중 오류가 발생했습니다.", e);
		}
	}

	// 내 자동이체 목록
	public List<AutoTransferDTO> getAutos(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return autoDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("자동이체 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 예약이체 실행 (스케줄러가 예약 시각에 호출) -> 이체했으면 true
	public boolean executeReserve(long reserveId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				ReservedTransferDTO r = reservedDAO.findByIdForUpdate(conn, reserveId);
				// 취소됐거나 이미 실행된 예약 -> 아무것도 안 함
				if (r == null || !r.isWaiting()) {
					conn.commit();
					return false;
				}

				String sourceKey = "RSV:" + reserveId;
				moneyService.transfer(conn,
						autoTx(r.getFromAccountId(), TxType.TRANSFER_OUT, r.getAmount(), "예약이체 → " + r.getToNumber(), sourceKey),
						autoTx(r.getToAccountId(), TxType.TRANSFER_IN, r.getAmount(), "예약이체 ← " + r.getFromNumber(), sourceKey));
				reservedDAO.complete(conn, reserveId);
				conn.commit();
				Notifier.sendToAccountOwner(r.getFromAccountId(), NotiType.MONEY, "예약이체 완료: " + r.getToNumber()
						+ "로 " + MoneyUtil.won(r.getAmount()), "/schedule?tab=reserve");
				return true;

			} catch (BankException e) {
				// 잔액 부족 등 -> 이체는 취소하고 실패 기록만 따로 저장
				DBUtil.rollback(conn);
				reservedDAO.fail(conn, reserveId, cut(e.getMessage()));
				ReservedTransferDTO failed = reservedDAO.findByIdForUpdate(conn, reserveId);
				conn.commit();
				if (failed != null) {
					Notifier.sendToAccountOwner(failed.getFromAccountId(), NotiType.MONEY, "예약이체 실패 (" + failed.getToNumber()
							+ ", " + MoneyUtil.won(failed.getAmount()) + "): " + e.getMessage(), "/schedule?tab=reserve");
				}
				return false;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("예약이체 실행 중 오류가 발생했습니다.", e);
		}
	}

	// 대기 중인 예약 전체 (서버 시작 시 스케줄러에 다시 등록)
	public List<ReservedTransferDTO> getWaitingReserves() {
		try (Connection conn = DBUtil.getConnection()) {
			return reservedDAO.findWaiting(conn);
		} catch (SQLException e) {
			throw new BankException("대기 예약 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 실행할 차례가 된 자동이체 전부 실행 (스케줄러가 몇 초마다 호출) -> 이체한 건수 반환
	public int runDueAutos() {
		List<Long> dueIds;
		try (Connection conn = DBUtil.getConnection()) {
			dueIds = autoDAO.findDueIds(conn, LocalDateTime.now());
		} catch (SQLException e) {
			throw new BankException("자동이체 조회 중 오류가 발생했습니다.", e);
		}

		// 하나가 실패해도 나머지는 계속
		int count = 0;
		for (long autoId : dueIds) {
			if (runAuto(autoId)) {
				count++;
			}
		}
		return count;
	}

	// 자동이체 1건 실행 -> 이체했으면 true
	public boolean runAuto(long autoTransferId) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				AutoTransferDTO t = autoDAO.findByIdForUpdate(conn, autoTransferId);
				LocalDateTime scheduled = (t == null) ? null : t.getNextRunAt();

				// 해지됐거나 아직 시각 전 -> 아무것도 안 함
				if (t == null || !t.isActive() || scheduled.isAfter(LocalDateTime.now())) {
					conn.commit();
					return false;
				}

				// 종료일 지남 -> 자동 해지
				if (t.getEndDate() != null && LocalDate.now().isAfter(t.getEndDate())) {
					autoDAO.stopByEndDate(conn, autoTransferId);
					conn.commit();
					Notifier.sendToAccountOwner(t.getFromAccountId(), NotiType.MONEY, "자동이체(→ " + t.getToNumber()
							+ ")가 종료일이 지나 끝났습니다.", "/schedule?tab=auto");
					return false;
				}

				// 회차마다 다른 키 (예정 시각을 초로 바꿔 붙임) -> 같은 회차 두 번 실행 방지
				String sourceKey = "AUTO:" + autoTransferId + ":" + scheduled.atZone(ZoneId.systemDefault()).toEpochSecond();

				boolean transferred = false;
				if (!moneyService.isProcessed(conn, t.getFromAccountId(), sourceKey)) {
					String label = t.getTransferCycle().getLabel();
					moneyService.transfer(conn,
							autoTx(t.getFromAccountId(), TxType.TRANSFER_OUT, t.getAmount(), "자동이체(" + label + ") → " + t.getToNumber(), sourceKey),
							autoTx(t.getToAccountId(), TxType.TRANSFER_IN, t.getAmount(), "자동이체(" + label + ") ← " + t.getFromNumber(), sourceKey));
					transferred = true;
				}
				autoDAO.markRun(conn, autoTransferId, nextRunAt(t));
				conn.commit();
				return transferred;

			} catch (BankException e) {
				// 잔액 부족 등 -> 이번 회차는 건너뛰고 다음 회차로
				DBUtil.rollback(conn);
				AutoTransferDTO t = autoDAO.findByIdForUpdate(conn, autoTransferId);
				if (t != null) {
					autoDAO.skipRun(conn, autoTransferId, nextRunAt(t));
				}
				conn.commit();
				if (t != null) {
					Notifier.sendToAccountOwner(t.getFromAccountId(), NotiType.MONEY, "자동이체 " + MoneyUtil.won(t.getAmount())
							+ " 실패 (" + e.getMessage() + ") - 다음 회차에 다시 시도합니다.", "/schedule?tab=auto");
				}
				return false;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("자동이체 실행 중 오류가 발생했습니다.", e);
		}
	}

	// 보내는 계좌 : 비밀번호 확인 + 원화 계좌인지
	private AccountDTO verifyFrom(Connection conn, String memberId, long fromId, String pin) throws SQLException {
		AccountDTO from = accountService.verifyPin(conn, memberId, fromId, pin);
		if (!from.isWonAccount()) {
			throw new BankException("입출금·저축 계좌에서만 예약·자동이체를 걸 수 있습니다.");
		}
		return from;
	}

	// 받는 계좌 확인 (같은 계좌 X, 정상 원화 계좌만)
	private AccountDTO checkTarget(Connection conn, long fromId, String toNumber) throws SQLException {
		AccountDTO to = accountService.findByNumber(conn, toNumber);
		if (to.getAccountId() == fromId) {
			throw new BankException("같은 계좌로는 보낼 수 없습니다.");
		}
		if (!to.isActive() || !to.isWonAccount()) {
			throw new BankException("받는 계좌(" + to.getAccountNumber() + ")는 이체를 받을 수 없는 계좌입니다.");
		}
		return to;
	}

	// 다음 실행 시각 (서버가 오래 꺼져 있어 밀린 회차는 건너뜀)
	private LocalDateTime nextRunAt(AutoTransferDTO t) {
		TransferCycle cycle = t.getTransferCycle();
		LocalDateTime next = cycle.next(t.getNextRunAt());
		LocalDateTime now = LocalDateTime.now();
		return next.isBefore(now) ? cycle.next(now) : next;
	}

	// 스케줄러가 만드는 거래 (중복 방지 키 포함)
	private TransactionDTO autoTx(long accountId, TxType type, BigDecimal amount, String description, String sourceKey) {
		TransactionDTO tx = new TransactionDTO(accountId, type, amount, description);
		tx.setSourceKey(sourceKey);
		return tx;
	}

	// 화면 값 -> 이체 주기
	private TransferCycle parseCycle(String value) {
		try {
			return TransferCycle.valueOf(value);
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new BankException("이체 주기를 선택해주세요.");
		}
	}

	// 실패 이유는 DB 200바이트 안에 (한글 1자 = 3바이트)
	private String cut(String message) {
		if (message == null) return null;
		return message.length() > 60 ? message.substring(0, 60) : message;
	}
}