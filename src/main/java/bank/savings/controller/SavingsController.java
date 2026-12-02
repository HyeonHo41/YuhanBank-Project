package bank.savings.controller;

import java.io.IOException;
import java.math.BigDecimal;

import bank.account.service.AccountService;
import bank.common.exception.BankException;
import bank.common.util.MoneyUtil;
import bank.member.dto.LoginUser;
import bank.savings.service.SavingsService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
@WebServlet("/savings/*")
public class SavingsController extends HttpServlet {

	private final SavingsService savingsService = new SavingsService();
	private final AccountService accountService = new AccountService();

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
			showIndex(req, resp, req.getParameter("tab"));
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
		case "/join":
			joinSavings(req, resp);
			break;
		case "/cancel":
			cancelSavings(req, resp);
			break;
		case "/deposit-open":
			openDeposit(req, resp);
			break;
		case "/deposit-cancel":
			cancelDeposit(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 적금 가입 처리
	private void joinSavings(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			savingsService.joinSavings(getMemberId(req), parseId(req.getParameter("accountId"), "출금 계좌를 선택해주세요."),
					req.getParameter("pin"), trim(req.getParameter("name")), req.getParameter("monthly"),
					req.getParameter("months"));

			flash(req, "적금에 가입했습니다. 1회차가 납입되었고, 이후 매월 자동으로 납입됩니다.");
			resp.sendRedirect(req.getContextPath() + "/savings?tab=savings");

		} catch (BankException e) {
			// 비밀번호는 다시 채워 주지 않음
			req.setAttribute("error", e.getMessage());
			req.setAttribute("accountId", req.getParameter("accountId"));
			req.setAttribute("name", trim(req.getParameter("name")));
			req.setAttribute("monthly", trim(req.getParameter("monthly")));
			req.setAttribute("months", req.getParameter("months"));
			showIndex(req, resp, "savings");
		}
	}

	// 적금 중도 해지 처리
	private void cancelSavings(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			BigDecimal refund = savingsService.cancelSavings(getMemberId(req),
					parseId(req.getParameter("savingsId"), "적금을 선택해주세요."));
			flash(req, "적금을 중도 해지했습니다. 돌려받은 원금: " + MoneyUtil.won(refund));
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/savings?tab=savings");
	}

	// 정기예금 가입 처리
	private void openDeposit(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			savingsService.openDeposit(getMemberId(req), parseId(req.getParameter("accountId"), "출금 계좌를 선택해주세요."),
					req.getParameter("pin"), req.getParameter("principal"), req.getParameter("months"));

			flash(req, "정기예금에 가입했습니다. 매월 이자가 자동으로 지급됩니다.");
			resp.sendRedirect(req.getContextPath() + "/savings?tab=deposit");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			req.setAttribute("accountId", req.getParameter("accountId"));
			req.setAttribute("principal", trim(req.getParameter("principal")));
			req.setAttribute("months", req.getParameter("months"));
			showIndex(req, resp, "deposit");
		}
	}

	// 정기예금 중도 해지 처리
	private void cancelDeposit(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			BigDecimal principal = savingsService.cancelDeposit(getMemberId(req),
					parseId(req.getParameter("depositId"), "예금을 선택해주세요."));
			flash(req, "정기예금을 중도 해지했습니다. 돌려받은 원금: " + MoneyUtil.won(principal));
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/savings?tab=deposit");
	}

	// 예금·적금 화면 (tab : savings / deposit) -> 내 원화 계좌 + 적금 목록 + 예금 목록 + 이율
	private void showIndex(HttpServletRequest req, HttpServletResponse resp, String tab) throws ServletException, IOException {
		String memberId = getMemberId(req);

		req.setAttribute("tab", "deposit".equals(tab) ? "deposit" : "savings");
		req.setAttribute("accounts", accountService.getWonAccounts(memberId));
		req.setAttribute("savingsList", savingsService.getSavings(memberId));
		req.setAttribute("deposits", savingsService.getDeposits(memberId));
		req.setAttribute("savingsRate", SavingsService.SAVINGS_RATE);
		req.setAttribute("depositRate", SavingsService.DEPOSIT_RATE);
		forward(req, resp, "savings/products");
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