package bank.card.controller;

import java.io.IOException;

import bank.account.service.AccountService;
import bank.card.dto.CardDTO;
import bank.card.service.CardService;
import bank.common.exception.BankException;
import bank.member.dto.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
@WebServlet("/card/*")
public class CardController extends HttpServlet {

	private final CardService cardService = new CardService();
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
		case "/issue":
			issue(req, resp);
			break;
		case "/limit":
			updateLimit(req, resp);
			break;
		case "/status":
			changeStatus(req, resp);
			break;
		case "/pin":
			changePin(req, resp);
			break;
		case "/close":
			close(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 카드 발급 처리
	private void issue(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			CardDTO card = cardService.issue(getMemberId(req), parseId(req.getParameter("accountId"), "연결 계좌를 선택해주세요."),
					req.getParameter("pin"), req.getParameter("pin2"), trim(req.getParameter("limit")));

			flash(req, "카드가 발급되었습니다. 카드번호: " + card.getCardNumber());
			resp.sendRedirect(req.getContextPath() + "/card");

		} catch (BankException e) {
			// 비밀번호는 다시 채워 주지 않음
			req.setAttribute("error", e.getMessage());
			req.setAttribute("accountId", req.getParameter("accountId"));
			req.setAttribute("limit", trim(req.getParameter("limit")));
			showIndex(req, resp);
		}
	}

	// 사용 한도 변경 처리
	private void updateLimit(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			cardService.updateLimit(getMemberId(req), parseId(req.getParameter("cardId"), "카드를 선택해주세요."),
					req.getParameter("limit"));
			flash(req, "카드 한도를 변경했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/card");
	}

	// 분실 정지 · 정지 해제 처리
	private void changeStatus(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			cardService.changeStatus(getMemberId(req), parseId(req.getParameter("cardId"), "카드를 선택해주세요."),
					req.getParameter("status"));
			flash(req, "LOCKED".equals(req.getParameter("status")) ? "카드를 분실 정지했습니다." : "카드 정지를 해제했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/card");
	}

	// 카드 비밀번호 변경 처리
	private void changePin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			cardService.changePin(getMemberId(req), parseId(req.getParameter("cardId"), "카드를 선택해주세요."),
					req.getParameter("oldPin"), req.getParameter("newPin"), req.getParameter("newPin2"));
			flash(req, "카드 비밀번호를 변경했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/card");
	}

	// 카드 해지 처리
	private void close(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			cardService.close(getMemberId(req), parseId(req.getParameter("cardId"), "카드를 선택해주세요."));
			flash(req, "카드를 해지했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/card");
	}

	// 카드 화면 -> 내 카드 목록 + 카드를 연결할 원화 계좌
	private void showIndex(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		String memberId = getMemberId(req);

		req.setAttribute("cards", cardService.getCards(memberId));
		req.setAttribute("accounts", accountService.getWonAccounts(memberId));
		req.setAttribute("maxLimit", CardService.MAX_LIMIT);
		forward(req, resp, "card/manage");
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