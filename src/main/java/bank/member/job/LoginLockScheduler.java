package bank.member.job;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;

import bank.common.exception.BankException;
import bank.common.scheduler.BankScheduler;
import bank.common.util.DBUtil;
import bank.member.dao.MemberDAO;
import bank.member.dto.MemberDTO;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;

// 현호작성
// 로그인 잠금 자동 해제 -> 잠근 순간 "잠금 시각에 해제" 작업을 1회 예약 (schedule)
public final class LoginLockScheduler {

	private static final Logger LOG = Logger.getLogger(LoginLockScheduler.class.getName());
	private static final MemberDAO memberDAO = new MemberDAO();

	private LoginLockScheduler() {
	}

	// until 시각에 잠금 해제 예약
	public static void scheduleUnlock(String memberId, LocalDateTime until) {
		// 초 단위 내림으로 조금 일찍 깨면 해제 조건에 안 걸려서 +1초
		long delay = Duration.between(LocalDateTime.now(), until).getSeconds() + 1;
		BankScheduler.once("로그인 잠금 해제-" + memberId, delay, () -> unlock(memberId));
	}

	// 서버 시작 시 잠겨 있는 회원들의 해제 예약을 다시 걸기 (서버가 꺼지면 예약이 사라져서)
	public static void restore() {
		try (Connection conn = DBUtil.getConnection()) {
			List<MemberDTO> locked = memberDAO.findLocked(conn);
			for (MemberDTO m : locked) {
				scheduleUnlock(m.getMemberId(), m.getLockedUntil());
			}
			LOG.info("로그인 잠금 " + locked.size() + "건 해제 예약");
		} catch (SQLException e) {
			throw new BankException("로그인 잠금 복구 중 오류가 발생했습니다.", e);
		}
	}

	// 잠금 해제 (잠금 시각이 지났을 때만 -> 그 사이 다시 잠겼으면 새 예약이 처리)
	private static void unlock(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			if (memberDAO.unlockIfExpired(conn, memberId) > 0) {
				LOG.info("로그인 잠금 자동 해제: " + memberId);
				Notifier.send(memberId, NotiType.SECURITY, "로그인 잠금이 자동으로 해제되었습니다. 다시 로그인할 수 있습니다.", null);
			}
		} catch (SQLException e) {
			throw new BankException("로그인 잠금 해제 중 오류가 발생했습니다.", e);
		}
	}
}
