package bank.security.service;

import java.util.ArrayList;
import java.util.logging.Logger;

import bank.common.listener.SessionRegistry;
import bank.common.scheduler.BankScheduler;
import bank.common.scheduler.TimeConfig;
import bank.member.dto.LoginUser;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;
import jakarta.servlet.http.HttpSession;

// 현호작성
// 자동 로그아웃 -> 감시 스레드가 15초마다 접속 중인 세션을 돌며, 마지막 활동 후 10분이 지난 로그인 세션을 끊음
public final class AutoLogoutWatcher {

	private static final Logger LOG = Logger.getLogger(AutoLogoutWatcher.class.getName());

	public static final String LAST_ACTIVE = "lastActive";   // 세션에 담는 마지막 활동 시각 (밀리초)

	private AutoLogoutWatcher() {
	}

	// 감시 스레드 시작 (서버 시작 시 1번)
	public static void start() {
		BankScheduler.every("자동 로그아웃 감시", TimeConfig.AUTO_LOGOUT_SCAN_SECONDS,
				TimeConfig.AUTO_LOGOUT_SCAN_SECONDS, AutoLogoutWatcher::check);
	}

	// 시간이 지난 로그인 세션 끊기 -> 끊은 수 반환
	public static int check() {
		int count = 0;
		// 도는 중에 세션이 생기거나 없어질 수 있어서 복사본으로 돎
		for (HttpSession session : new ArrayList<>(SessionRegistry.all())) {
			try {
				LoginUser user = (LoginUser) session.getAttribute("loginUser");
				if (user != null && isExpired(session)) {
					session.invalidate();
					count++;
					LOG.info("자동 로그아웃: " + user.getMemberId());
					Notifier.send(user.getMemberId(), NotiType.SECURITY,
							(TimeConfig.AUTO_LOGOUT_SECONDS / 60) + "분 동안 사용하지 않아 자동 로그아웃되었습니다.", null);
				}
			} catch (IllegalStateException alreadyInvalid) {
				// 그 사이에 사용자가 직접 로그아웃한 세션 -> 무시
			}
		}
		return count;
	}

	// 마지막 활동 후 10분이 지났는지 (기록이 없으면 아직 아님)
	public static boolean isExpired(HttpSession session) {
		Long last = (Long) session.getAttribute(LAST_ACTIVE);
		return last != null && System.currentTimeMillis() - last > TimeConfig.AUTO_LOGOUT_SECONDS * 1000L;
	}

	// 활동 시각 갱신 (요청이 올 때마다 LoginFilter가 호출)
	public static void touch(HttpSession session) {
		session.setAttribute(LAST_ACTIVE, System.currentTimeMillis());
	}

	// 자동 로그아웃까지 남은 초 (화면 카운트다운용)
	public static long remainingSeconds(HttpSession session) {
		Long last = (Long) session.getAttribute(LAST_ACTIVE);
		if (last == null) {
			return TimeConfig.AUTO_LOGOUT_SECONDS;
		}
		long left = TimeConfig.AUTO_LOGOUT_SECONDS - (System.currentTimeMillis() - last) / 1000;
		return Math.max(0, left);
	}
}
