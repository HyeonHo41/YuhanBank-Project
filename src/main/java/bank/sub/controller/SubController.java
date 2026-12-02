package bank.sub.controller;

import java.io.IOException;
import java.math.BigDecimal;

import bank.account.dto.AccountDTO;
import bank.common.exception.BankException;
import bank.common.util.MoneyUtil;
import bank.account.service.AccountService;
import bank.member.dto.LoginUser;
import bank.sub.service.SubService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 성현작성
@WebServlet("/sub/*")
public class SubController extends HttpServlet {

	private final SubService subService = new SubService();
	private final AccountService accountService = new AccountService();

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
			showIndex(req, resp);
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
		case "/open":
			open(req, resp);
			break;
		case "/close":
			close(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}
	
	// 청약 통장 개설 처리
	private void open(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			AccountDTO account = subService.open(getMemberId(req), req.getParameter("pin"), req.getParameter("pin2"),
					req.getParameter("monthly"),
					parseId(req.getParameter("autoPayAccountId"), "자동 납입 계좌를 선택해주세요."),
					req.getParameter("autoPayPin"));

			flash(req, "청약 통장이 개설되었습니다. 계좌번호: " + account.getAccountNumber()
					+ " / 매달 " + MoneyUtil.won(MoneyUtil.parseWon(req.getParameter("monthly"))) + "이 자동 납입됩니다.");
			resp.sendRedirect(req.getContextPath() + "/sub");

		} catch (BankException e) {
			// 비밀번호(청약·자동 납입 계좌 둘 다)는 다시 채워 주지 않음
			req.setAttribute("error", e.getMessage());
			keepInput(req);
			showIndex(req, resp);
		}
	}

	// 청약 통장 해지 처리 (잔액 전부 환급)
	private void close(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			BigDecimal refunded = subService.close(getMemberId(req),
					parseId(req.getParameter("subAccountId"), "해지할 청약 통장을 선택해주세요."),
					req.getParameter("pin"),
					parseId(req.getParameter("refundAccountId"), "환급받을 계좌를 선택해주세요."));

			flash(req, "청약 통장이 해지되었습니다. 환급액: " + MoneyUtil.won(refunded));
		} catch (BankException e) {
			// 청약 화면의 내 청약 통장 영역에서 해지 -> 실패 메시지도 같은 화면으로
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/sub");
	}
	
	// 청약 화면 -> 내 청약 계좌(없으면 개설 폼) + 납입 내역 + 회차 목록 + 내 추첨 결과 + 원화 계좌
	private void showIndex(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		String memberId = getMemberId(req);

		req.setAttribute("subscription", subService.getMySubscription(memberId));
		req.setAttribute("payments", subService.getPayments(memberId));
		req.setAttribute("draws", subService.getDraws());
		req.setAttribute("prizes", subService.getMyPrizes(memberId));
		req.setAttribute("accounts", accountService.getWonAccounts(memberId));
		forward(req, resp, "sub/subscription");
	}
	
	// 실패 시 입력값 유지 (비밀번호 제외)
	private void keepInput(HttpServletRequest req) {
		req.setAttribute("monthly", trim(req.getParameter("monthly")));
		req.setAttribute("autoPayAccountId", req.getParameter("autoPayAccountId"));
	}
	
	// 로그인한 회원 아이디 (LoginFilter가 로그인 확인을 마친 뒤라 null 아님)
	private String getMemberId(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		return ((LoginUser) session.getAttribute("loginUser")).getMemberId();
	}
	
	// redirect 뒤 화면에 한 번 보여 줄 메시지 (header.jspf에서 꺼내고 지움)
	private void flash(HttpServletRequest req, String message) {
		flash(req, "ok", message);
	}

	private void flash(HttpServletRequest req, String kind, String message) {
		HttpSession session = req.getSession();
		session.setAttribute("flashKind", kind);
		session.setAttribute("flash", message);
	}

	// 번호(PK) 파라미터 -> long
	private long parseId(String value, String message) {
		value = trim(value);
		if (value == null || !value.matches("\\d{1,18}")) {
			throw new BankException(message);
		}
		return Long.parseLong(value);
	}

	private String trim(String value) {
		if (value == null) return null;
		value = value.trim();
		return value.isEmpty() ? null : value;
	}
	
	private void forward(HttpServletRequest req, HttpServletResponse resp, String view)
			throws ServletException, IOException {
		req.getRequestDispatcher("/WEB-INF/views/" + view + ".jsp").forward(req, resp);
	}
}