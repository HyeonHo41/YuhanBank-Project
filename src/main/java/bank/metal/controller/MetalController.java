package bank.metal.controller;

import java.io.IOException;
import java.util.List;

import bank.account.service.AccountService;
import bank.member.dto.LoginUser;
import bank.metal.dto.MetalPriceDTO;
import bank.metal.service.MetalService;
import bank.common.exception.BankException;
import bank.common.util.MoneyUtil;
import bank.metal.dto.MetalHistoryDTO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 성현작성
@WebServlet("/metal/*")
public class MetalController extends HttpServlet {

	private final MetalService metalService = new MetalService();
	private final AccountService accountService = new AccountService();

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
			showIndex(req, resp, req.getParameter("tab"));
			break;
		case "/prices":
			prices(req, resp);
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
		case "/trade":
			trade(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 금·은 매수·매도 처리 (바로 처리 -> 결과를 메시지로 보여 주고 같은 화면으로)
	private void trade(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			MetalHistoryDTO h = metalService.trade(getMemberId(req),
					parseId(req.getParameter("accountId"), "출금·입금할 원화 계좌를 선택해주세요."),
					req.getParameter("pin"), req.getParameter("metalType"), req.getParameter("tradeType"),
					req.getParameter("gram"));

			flash(req, h.getMetalType().getLabel() + " " + h.getMetalAmount().toPlainString() + "g "
					+ h.getTradeType().getLabel() + " 완료 (" + MoneyUtil.won(h.getTotalAmount())
					+ ", 1g당 " + MoneyUtil.won(h.getMetalPrice()) + ")");
			resp.sendRedirect(req.getContextPath() + "/metal");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			keepInput(req);
			showIndex(req, resp, "trade");
		}
	}
	
	// 실시간 금·은 시세 (화면 전광판에서 fetch로 몇 초마다 호출 -> JSON으로 돌려줌)
	private void prices(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		List<MetalPriceDTO> prices = metalService.getPrices();

		// 시세는 계속 바뀜 -> 브라우저가 이전 응답을 저장해 두지 않게
		resp.setHeader("Cache-Control", "no-store");
		resp.setContentType("application/json; charset=UTF-8");

		// [{"code":"GOLD","label":"금","price":"98500.00","change":"120.00","updatedAt":"2026-12-02T15:07:10"}, ...]
		StringBuilder sb = new StringBuilder("[");
		for (int i = 0; i < prices.size(); i++) {
			MetalPriceDTO p = prices.get(i);
			if (i > 0) sb.append(",");

			sb.append("{\"code\":\"").append(p.getMetalType().name()).append("\"")
				.append(",\"label\":\"").append(p.getMetalType().getLabel()).append("\"")
				.append(",\"price\":\"").append(p.getPricePerGram().toPlainString()).append("\"")
				.append(",\"change\":\"").append(p.getChange().toPlainString()).append("\"")
				.append(",\"updatedAt\":\"").append(p.getUpdatedAt()).append("\"}");
		}
		sb.append("]");

		resp.getWriter().write(sb.toString());
	}

	// 금·은 화면 (tab : trade / history) -> 시세 + 내 원화 계좌 + 보유량 + 거래 내역
	private void showIndex(HttpServletRequest req, HttpServletResponse resp, String tab) throws ServletException, IOException {
		String memberId = getMemberId(req);

		req.setAttribute("tab", "history".equals(tab) ? "history" : "trade");
		req.setAttribute("prices", metalService.getPrices());
		req.setAttribute("accounts", accountService.getWonAccounts(memberId));
		req.setAttribute("holdings", metalService.getHoldings(memberId));
		req.setAttribute("histories", metalService.getHistories(memberId));
		forward(req, resp, "metal/trade");
	}
	
	// 실패 시 입력값 유지 (비밀번호 제외)
	private void keepInput(HttpServletRequest req) {
		req.setAttribute("accountId", req.getParameter("accountId"));
		req.setAttribute("metalType", req.getParameter("metalType"));
		req.setAttribute("tradeType", req.getParameter("tradeType"));
		req.setAttribute("gram", trim(req.getParameter("gram")));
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