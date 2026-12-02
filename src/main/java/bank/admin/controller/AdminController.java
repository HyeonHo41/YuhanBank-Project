package bank.admin.controller;

import java.io.IOException;

import bank.admin.service.AdminService;
import bank.common.exception.BankException;
import bank.member.dto.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
// 관리자 화면 (/admin 아래라 LoginFilter가 관리자만 통과시킴, 점검 일정은 MaintenanceController)
@WebServlet("/admin/*")
public class AdminController extends HttpServlet {

	private final AdminService adminService = new AdminService();

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
			req.setAttribute("summary", adminService.getSummary());
			forward(req, resp, "admin/dashboard");
			break;
		case "/members":
			req.setAttribute("q", req.getParameter("q"));
			req.setAttribute("list", adminService.getMembers(req.getParameter("q")));
			forward(req, resp, "admin/members");
			break;
		case "/accounts":
			req.setAttribute("list", adminService.getAccounts());
			forward(req, resp, "admin/accounts");
			break;
		case "/suspicious":
			req.setAttribute("list", adminService.getSuspicious());
			forward(req, resp, "admin/suspicious");
			break;
		case "/inquiries":
			req.setAttribute("list", adminService.getInquiries());
			forward(req, resp, "admin/inquiries");
			break;
		case "/stats":
			stats(req, resp);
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
		case "/member-status":
			changeMemberStatus(req, resp);
			break;
		case "/account-unlock":
			unlockAccount(req, resp);
			break;
		case "/suspicious-check":
			checkSuspicious(req, resp);
			break;
		case "/inquiry-answer":
			answerInquiry(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 회원 정지 · 해제 처리
	private void changeMemberStatus(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			adminService.changeMemberStatus(getAdminId(req), req.getParameter("memberId"), req.getParameter("status"));
			flash(req, "ok", "회원 상태를 변경했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/admin/members");
	}

	// 계좌 잠금 해제 처리
	private void unlockAccount(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			adminService.unlockAccount(parseId(req.getParameter("accountId"), "계좌를 선택해주세요."));
			flash(req, "ok", "계좌 잠금을 해제했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/admin/accounts");
	}

	// 이상 거래 확인 처리
	private void checkSuspicious(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			adminService.checkSuspicious(getAdminId(req), parseId(req.getParameter("logId"), "기록을 선택해주세요."));
			flash(req, "ok", "이상 거래 기록을 확인 처리했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/admin/suspicious");
	}

	// 문의 답변 처리
	private void answerInquiry(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			adminService.answerInquiry(getAdminId(req), parseId(req.getParameter("inquiryId"), "문의를 선택해주세요."),
					req.getParameter("answer"));
			flash(req, "ok", "답변을 등록했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/admin/inquiries");
	}

	// 통계 화면
	private void stats(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		req.setAttribute("members", adminService.getMemberStats());
		req.setAttribute("accounts", adminService.getAccountStats());
		req.setAttribute("todayTx", adminService.getTodayTxStats());
		req.setAttribute("daily", adminService.getDailyTxStats());
		req.setAttribute("products", adminService.getProductStats());
		forward(req, resp, "admin/stats");
	}

	// 로그인한 관리자 아이디 (LoginFilter가 관리자 확인을 마친 뒤라 null 아님)
	private String getAdminId(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		return ((LoginUser) session.getAttribute("loginUser")).getMemberId();
	}

	// redirect 뒤 화면에 한 번 보여 줄 메시지 (header.jspf에서 꺼내고 지움)
	private void flash(HttpServletRequest req, String kind, String message) {
		HttpSession session = req.getSession();
		session.setAttribute("flashKind", kind);
		session.setAttribute("flash", message);
	}

	// 번호(PK) 파라미터 -> long
	private long parseId(String value, String message) {
		if (value == null || !value.trim().matches("\\d{1,18}")) {
			throw new BankException(message);
		}
		return Long.parseLong(value.trim());
	}

	private void forward(HttpServletRequest req, HttpServletResponse resp, String view)
			throws ServletException, IOException {
		req.getRequestDispatcher("/WEB-INF/views/" + view + ".jsp").forward(req, resp);
	}
}
