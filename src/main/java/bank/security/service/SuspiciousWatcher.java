package bank.security.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;

import bank.common.exception.BankException;
import bank.common.scheduler.BankScheduler;
import bank.common.scheduler.TimeConfig;
import bank.common.util.DBUtil;
import bank.common.util.MoneyUtil;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;
import bank.security.dao.SuspiciousDAO;
import bank.security.dto.SuspiciousLogDTO;

// 현호작성
// 이상 거래 감지 -> 감시 스레드가 10초마다 최근 600초 거래내역을 검사해서 규칙에 걸리면 SUSPICIOUS_LOG에 기록
public final class SuspiciousWatcher {

	private static final Logger LOG = Logger.getLogger(SuspiciousWatcher.class.getName());

	// 감지 기준 상수선언
	public static final BigDecimal LARGE_AMOUNT = new BigDecimal("1000000");   // 고액 기준
	public static final int LARGE_COUNT = 3;                                   // 고액 반복 횟수 기준
	public static final BigDecimal LARGE_GIFT = new BigDecimal("5000000");     // 고액 증여 기준

	private static final SuspiciousDAO suspiciousDAO = new SuspiciousDAO();

	private SuspiciousWatcher() {
	}

	// 감시 스레드 시작 (서버 시작 시 1번)
	public static void start() {
		BankScheduler.every("이상 거래 감시", TimeConfig.SUSPICIOUS_SCAN_SECONDS,
				TimeConfig.SUSPICIOUS_SCAN_SECONDS, SuspiciousWatcher::scan);
	}

	// 최근 구간 검사 -> 새로 기록한 건수 반환
	public static int scan() {
		LocalDateTime from = LocalDateTime.now().minusSeconds(TimeConfig.SUSPICIOUS_WINDOW_SECONDS);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				int count = 0;

				// 규칙 1 : 고액 반복 출금
				for (SuspiciousLogDTO c : suspiciousDAO.findRepeatedLarge(conn, from, LARGE_AMOUNT, LARGE_COUNT)) {
					c.setReason(TimeConfig.SUSPICIOUS_WINDOW_SECONDS + "초 안에 " + MoneyUtil.won(LARGE_AMOUNT)
							+ " 이상 출금 " + c.getTxCount() + "회 (합계 " + MoneyUtil.won(c.getTotalAmount()) + ")");
					if (record(conn, c, from)) count++;
				}

				// 규칙 2 : 고액 증여
				for (SuspiciousLogDTO c : suspiciousDAO.findLargeGifts(conn, from, LARGE_GIFT)) {
					c.setReason(MoneyUtil.won(LARGE_GIFT) + " 이상 고액 증여 " + c.getTxCount()
							+ "건 (합계 " + MoneyUtil.won(c.getTotalAmount()) + ")");
					if (record(conn, c, from)) count++;
				}

				conn.commit();
				return count;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("이상 거래 검사 중 오류가 발생했습니다.", e);
		}
	}

	// 관리자 화면용 목록
	public static List<SuspiciousLogDTO> getLogs(boolean uncheckedOnly) {
		try (Connection conn = DBUtil.getConnection()) {
			return suspiciousDAO.findAll(conn, uncheckedOnly);
		} catch (SQLException e) {
			throw new BankException("이상 거래 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 관리자 확인 처리
	public static void check(long logId, String adminId) {
		try (Connection conn = DBUtil.getConnection()) {
			if (suspiciousDAO.markChecked(conn, logId, adminId) == 0) {
				throw new BankException("이미 확인했거나 없는 기록입니다.");
			}
		} catch (SQLException e) {
			throw new BankException("이상 거래 확인 처리 중 오류가 발생했습니다.", e);
		}
	}

	// 구간 안에 같은 기록이 없을 때만 저장 (10초마다 돌아서 이 확인이 없으면 같은 건이 계속 쌓임)
	private static boolean record(Connection conn, SuspiciousLogDTO c, LocalDateTime from) throws SQLException {
		if (suspiciousDAO.existsRecent(conn, c.getAccountId(), c.getDetectType(), from)) {
			return false;
		}
		suspiciousDAO.insert(conn, c);
		LOG.warning("이상 거래 감지: " + c.getAccountNumber() + " - " + c.getReason());
		Notifier.sendAdmins("[이상 거래] " + c.getMemberId() + " / " + c.getAccountNumber() + " : " + c.getReason(),
				"/admin/suspicious");
		Notifier.send(c.getMemberId(), NotiType.SECURITY, "고객님 계좌(" + c.getAccountNumber() + ")에서 평소와 다른 거래가 "
				+ "감지되어 확인 중입니다. 본인 거래가 아니면 고객센터로 연락주세요.", "/inquiry");
		return true;
	}
}
