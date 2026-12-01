package bank.account.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import bank.account.dto.AccountDTO;
import bank.account.service.AccountService;
import bank.common.exception.BankException;
import bank.common.util.MoneyUtil;
import bank.member.dto.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
@WebServlet("/account/*")
public class AccountController extends HttpServlet {

	private final AccountService accountService = new AccountService();

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
		case "/list":
			list(req, resp);
			break;
		case "/open":
			forward(req, resp, "account/open");
			break;
		case "/trade":
			showTrade(req, resp, req.getParameter("tab"));
			break;
		case "/transfer":
			showTransfer(req, resp);
			break;
		case "/receiver":
			receiver(req, resp);
			break;
		case "/history":
			history(req, resp);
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
		case "/deposit":
			deposit(req, resp);
			break;
		case "/withdraw":
			withdraw(req, resp);
			break;
		case "/transfer":
			transfer(req, resp);
			break;
		case "/close":
			close(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 내 계좌 목록 + 원화 총잔액
	private void list(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		List<AccountDTO> accounts = accountService.getMyAccounts(getMemberId(req));

		// 해지 계좌·외화·청약은 총잔액에서 제외
		BigDecimal total = BigDecimal.ZERO;
		for (AccountDTO a : accounts) {
			if (!a.isClosed() && a.isWonAccount()) {
				total = total.add(a.getBalance());
			}
		}
		req.setAttribute("accounts", accounts);
		req.setAttribute("total", total);
		forward(req, resp, "account/list");
	}

	// 계좌 개설 처리
	private void open(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		String type = req.getParameter("type");
		String initial = trim(req.getParameter("initial"));

		try {
			AccountDTO account = accountService.open(getMemberId(req), type,
					req.getParameter("pin"), req.getParameter("pin2"), initial);

			flash(req, "계좌가 개설되었습니다. 계좌번호: " + account.getAccountNumber()
					+ " / 잔액: " + MoneyUtil.won(account.getBalance()));
			resp.sendRedirect(req.getContextPath() + "/account/list");

		} catch (BankException e) {
			// 비밀번호는 다시 채워 주지 않음
			req.setAttribute("error", e.getMessage());
			req.setAttribute("type", type);
			req.setAttribute("initial", initial);
			forward(req, resp, "account/open");
		}
	}

	// 입금 처리
	private void deposit(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			BigDecimal balance = accountService.deposit(getMemberId(req),
					parseId(req.getParameter("accountId")), req.getParameter("amount"));

			flash(req, "입금되었습니다. 현재 잔액: " + MoneyUtil.won(balance));
			resp.sendRedirect(req.getContextPath() + "/account/trade?tab=deposit");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			showTrade(req, resp, "deposit");
		}
	}

	// 출금 처리
	private void withdraw(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			BigDecimal balance = accountService.withdraw(getMemberId(req),
					parseId(req.getParameter("accountId")), req.getParameter("pin"), req.getParameter("amount"));

			flash(req, "출금되었습니다. 현재 잔액: " + MoneyUtil.won(balance));
			resp.sendRedirect(req.getContextPath() + "/account/trade?tab=withdraw");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			showTrade(req, resp, "withdraw");
		}
	}

	// 계좌이체 처리
	private void transfer(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		String toNumber = trim(req.getParameter("toNumber"));
		String amount = req.getParameter("amount");

		try {
			BigDecimal balance = accountService.transfer(getMemberId(req),
					parseId(req.getParameter("accountId")), req.getParameter("pin"), toNumber, amount,
					req.getParameter("otp"));

			flash(req, toNumber + " 계좌로 " + MoneyUtil.won(MoneyUtil.parseWon(amount))
					+ " 이체되었습니다. 현재 잔액: " + MoneyUtil.won(balance));
			resp.sendRedirect(req.getContextPath() + "/account/transfer");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			showTransfer(req, resp);
		}
	}

	// 받는 사람 이름 확인 (화면에서 fetch로 호출 -> 글자만 돌려줌)
	private void receiver(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		resp.setContentType("text/plain; charset=UTF-8");
		try {
			resp.getWriter().write(accountService.getReceiverName(req.getParameter("toNumber")));
		} catch (BankException e) {
			resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			resp.getWriter().write(e.getMessage());
		}
	}

	// 거래내역 조회 (계좌를 안 고르면 첫 번째 계좌, 기간을 비우면 최근 1개월)
	private void history(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		String memberId = getMemberId(req);
		List<AccountDTO> accounts = accountService.getMyAccounts(memberId);
		req.setAttribute("accounts", accounts);

		try {
			LocalDate to = parseDate(req.getParameter("to"));
			LocalDate from = parseDate(req.getParameter("from"));
			if (to == null) to = LocalDate.now();
			if (from == null) from = to.minusMonths(1);
			req.setAttribute("from", from);
			req.setAttribute("to", to);

			String accountParam = trim(req.getParameter("accountId"));
			if (accountParam == null && !accounts.isEmpty()) {
				accountParam = String.valueOf(accounts.get(0).getAccountId());
			}
			if (accountParam != null) {
				long accountId = parseId(accountParam);
				req.setAttribute("selectedId", accountId);
				req.setAttribute("histories", accountService.getHistory(memberId, accountId, from, to));
			}
		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
		}
		forward(req, resp, "account/history");
	}

	// 계좌 해지 처리
	private void close(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			accountService.close(getMemberId(req), parseId(req.getParameter("accountId")), req.getParameter("pin"));
			flash(req, "계좌가 해지되었습니다.");
		} catch (BankException e) {
			// 목록 화면에서 해지 -> 실패 메시지도 목록으로
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/account/list");
	}

	// 입출금 화면 (tab : deposit / withdraw)
	private void showTrade(HttpServletRequest req, HttpServletResponse resp, String tab) throws ServletException, IOException {
		req.setAttribute("tab", "withdraw".equals(tab) ? "withdraw" : "deposit");
		req.setAttribute("accounts", accountService.getWonAccounts(getMemberId(req)));
		forward(req, resp, "account/trade");
	}

	// 이체 화면 (실패 시 입력값 유지, 비밀번호 제외)
	private void showTransfer(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		req.setAttribute("accounts", accountService.getWonAccounts(getMemberId(req)));
		req.setAttribute("toNumber", trim(req.getParameter("toNumber")));
		req.setAttribute("amount", trim(req.getParameter("amount")));
		forward(req, resp, "account/transfer");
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

	// 계좌 번호(PK) 파라미터 -> long
	private long parseId(String value) {
		value = trim(value);
		if (value == null || !value.matches("\\d{1,18}")) {
			throw new BankException("계좌를 선택해주세요.");
		}
		return Long.parseLong(value);
	}

	// 날짜 파라미터 -> LocalDate (비어 있으면 null)
	private LocalDate parseDate(String value) {
		value = trim(value);
		if (value == null) return null;
		try {
			return LocalDate.parse(value);
		} catch (DateTimeParseException e) {
			throw new BankException("날짜는 YYYY-MM-DD 형식으로 입력해주세요.");
		}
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