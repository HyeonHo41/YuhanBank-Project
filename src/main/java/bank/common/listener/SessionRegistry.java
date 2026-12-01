package bank.common.listener;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.annotation.WebListener;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionIdListener;
import jakarta.servlet.http.HttpSessionListener;

// 현호작성
// 접속 중인 세션 목록 (세션이 생기거나 없어질 때 Tomcat이 자동 호출 -> 자동 로그아웃 감시 스레드가 이 목록을 돌며 확인)
@WebListener
public class SessionRegistry implements HttpSessionListener, HttpSessionIdListener {

	// 세션 아이디 -> 세션 (요청 스레드와 감시 스레드가 같이 써서 ConcurrentHashMap)
	private static final Map<String, HttpSession> SESSIONS = new ConcurrentHashMap<>();

	// 세션 생성 -> 목록에 추가
	@Override
	public void sessionCreated(HttpSessionEvent se) {
		SESSIONS.put(se.getSession().getId(), se.getSession());
	}

	// 세션 종료 (로그아웃·만료) -> 목록에서 삭제
	@Override
	public void sessionDestroyed(HttpSessionEvent se) {
		SESSIONS.remove(se.getSession().getId());
	}

	// 로그인 후 changeSessionId()로 아이디가 바뀜 -> 목록의 key도 교체
	@Override
	public void sessionIdChanged(HttpSessionEvent se, String oldSessionId) {
		SESSIONS.remove(oldSessionId);
		SESSIONS.put(se.getSession().getId(), se.getSession());
	}

	// 접속 중인 세션 전체
	public static Collection<HttpSession> all() {
		return SESSIONS.values();
	}

	// 접속 중인 세션 수 (관리자 통계)
	public static int size() {
		return SESSIONS.size();
	}
}
