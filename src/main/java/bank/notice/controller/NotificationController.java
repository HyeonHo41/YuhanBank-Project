package bank.notice.controller;

import java.io.IOException;

import bank.member.dto.LoginUser;
import bank.notice.service.Notifier;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
@WebServlet("/notice/*")
public class NotificationController extends HttpServlet {

	private static final int LIST_SIZE = 100;   // 알림함에 보여 줄 최근 알림 수

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
			list(req, resp);
			break;
		case "/go":
			go(req, resp);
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
		case "/read-all":
			readAll(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 알림함 화면
	private void list(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		req.setAttribute("list", Notifier.getRecent(getMemberId(req), LIST_SIZE));
		req.getRequestDispatcher("/WEB-INF/views/notice/list.jsp").forward(req, resp);
	}

	// 알림 누름 -> 읽음 처리 후 연결된 화면으로 이동 (연결 주소가 없으면 알림함)
	private void go(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		String idText = req.getParameter("id");
		String link = null;
		if (idText != null && idText.matches("\\d{1,18}")) {
			link = Notifier.read(getMemberId(req), Long.parseLong(idText));
		}
		// 우리 사이트 안의 주소("/"로 시작)만 이동 -> 외부 주소로 보내는 것 방지
		boolean inside = link != null && link.startsWith("/") && !link.startsWith("//");
		resp.sendRedirect(req.getContextPath() + (inside ? link : "/notice"));
	}

	// 전부 읽음 처리
	private void readAll(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		Notifier.readAll(getMemberId(req));
		HttpSession session = req.getSession();
		session.setAttribute("flashKind", "ok");
		session.setAttribute("flash", "모든 알림을 읽음으로 표시했습니다.");
		resp.sendRedirect(req.getContextPath() + "/notice");
	}

	// 로그인한 회원 아이디 (LoginFilter가 로그인 확인을 마친 뒤라 null 아님)
	private String getMemberId(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		return ((LoginUser) session.getAttribute("loginUser")).getMemberId();
	}
}
