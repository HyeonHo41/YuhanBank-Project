package bank.security.controller;

import java.io.IOException;

import bank.common.scheduler.TimeConfig;
import bank.member.dto.LoginUser;
import bank.notice.service.Notifier;
import bank.security.service.AutoLogoutWatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 현호작성
// 화면 오른쪽 위 자동 로그아웃 카운트다운 -> fetch로 호출, JSON 글자만 돌려줌
@WebServlet("/session/*")
public class SessionController extends HttpServlet {

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/remaining":
			writeRemaining(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	@Override
	protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/extend":
			// 활동 시각 갱신은 LoginFilter가 이미 함 -> 남은 시간만 돌려줌
			writeRemaining(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 남은 시간 + 안 읽은 알림 수 -> {"seconds":540,"warning":60,"unread":3}
	private void writeRemaining(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		long seconds = AutoLogoutWatcher.remainingSeconds(req.getSession());
		LoginUser loginUser = (LoginUser) req.getSession().getAttribute("loginUser");
		int unread = Notifier.unreadCount(loginUser.getMemberId());

		resp.setContentType("application/json; charset=UTF-8");
		resp.getWriter().write("{\"seconds\":" + seconds + ",\"warning\":" + TimeConfig.AUTO_LOGOUT_WARNING
				+ ",\"unread\":" + unread + "}");
	}
}
