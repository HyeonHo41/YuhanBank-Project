package bank.gift.controller;

import java.io.IOException;

import bank.account.service.AccountService;
import bank.common.exception.BankException;
import bank.common.util.MoneyUtil;
import bank.gift.dto.GiftDTO;
import bank.gift.service.GiftService;
import bank.member.dto.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
@WebServlet("/gift/*")
public class GiftController extends HttpServlet {

	private final GiftService giftService = new GiftService();
	private final AccountService accountService = new AccountService();

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
			show(req, resp, req.getParameter("tab"));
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
		case "/send":
			send(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 증여 처리
	private void send(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			GiftDTO gift = giftService.send(getMemberId(req), parseId(req.getParameter("accountId")),
					req.getParameter("pin"), trim(req.getParameter("toNumber")), trim(req.getParameter("receiverName")),
					req.getParameter("amount"), req.getParameter("otp"));

			flash(req, gift.getReceiverName() + "님에게 " + MoneyUtil.won(gift.getGiftAmount()) + " 증여했어요. "
					+ "차감 " + MoneyUtil.won(gift.getTaxAmount()) + " · 받는 분 입금 " + MoneyUtil.won(gift.getReceiveAmount()));
			resp.sendRedirect(req.getContextPath() + "/gift?tab=history");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			req.setAttribute("accountId", req.getParameter("accountId"));
			req.setAttribute("toNumber", trim(req.getParameter("toNumber")));
			req.setAttribute("receiverName", trim(req.getParameter("receiverName")));
			req.setAttribute("amount", trim(req.getParameter("amount")));
			show(req, resp, "send");
		}
	}

	// 증여 화면 (tab : send / history)
	private void show(HttpServletRequest req, HttpServletResponse resp, String tab) throws ServletException, IOException {
		String memberId = getMemberId(req);

		req.setAttribute("tab", "history".equals(tab) ? "history" : "send");
		req.setAttribute("accounts", accountService.getWonAccounts(memberId));
		req.setAttribute("gifts", giftService.getHistory(memberId));
		forward(req, resp, "gift/gift");
	}

	// 로그인한 회원 아이디 (LoginFilter가 로그인 확인을 마친 뒤라 null 아님)
	private String getMemberId(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		return ((LoginUser) session.getAttribute("loginUser")).getMemberId();
	}

	// redirect 뒤 화면에 한 번 보여 줄 메시지 (header.jspf에서 꺼내고 지움)
	private void flash(HttpServletRequest req, String message) {
		HttpSession session = req.getSession();
		session.setAttribute("flashKind", "ok");
		session.setAttribute("flash", message);
	}

	// 계좌 번호(PK) 파라미터 -> long
	private long parseId(String value) {
		value = trim(value);
		if (value == null || !value.matches("\\d{1,18}")) {
			throw new BankException("보내는 계좌를 선택해주세요.");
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
