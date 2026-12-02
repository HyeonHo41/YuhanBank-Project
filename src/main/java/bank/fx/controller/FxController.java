package bank.fx.controller;

import java.io.IOException;
import java.util.List;

import bank.account.service.AccountService;
import bank.fx.dto.ExchangeRateDTO;
import bank.fx.service.FxService;
import bank.member.dto.LoginUser;
import bank.account.dto.AccountDTO;
import bank.common.exception.BankException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


// 성현작성
@WebServlet("/fx/*")
public class FxController extends HttpServlet {

	private final FxService fxService = new FxService();
	private final AccountService accountService = new AccountService();
	
	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
			showIndex(req, resp, req.getParameter("tab"));
			break;
		case "/rates":
			rates(req, resp);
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
		case "/exchange":
			exchange(req, resp);
			break;
		case "/close":
			close(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}
	
	// 외화 계좌 개설 처리
	private void open(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			AccountDTO account = fxService.openForeignAccount(getMemberId(req),
					req.getParameter("pin"), req.getParameter("pin2"));

			flash(req, "외화 계좌가 개설되었습니다. 계좌번호: " + account.getAccountNumber());
			resp.sendRedirect(req.getContextPath() + "/fx");

		} catch (BankException e) {
			// 비밀번호는 다시 채워 주지 않음
			req.setAttribute("error", e.getMessage());
			showIndex(req, resp, "exchange");
		}
	}
	
	// 환전 신청 처리 -> 처리 중으로 기록하고 바로 환전 내역 탭으로 (몇 초 뒤 완료·실패로 바뀜)
	private void exchange(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			fxService.requestExchange(getMemberId(req), parseId(req.getParameter("accountId"), "출금·입금할 원화 계좌를 선택해주세요."),
					req.getParameter("pin"), req.getParameter("currency"), req.getParameter("type"),
					req.getParameter("amount"));

			flash(req, "환전이 신청되었습니다. 잠시 후 처리 결과가 환전 내역에 표시됩니다.");
			resp.sendRedirect(req.getContextPath() + "/fx?tab=history");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			keepInput(req);
			showIndex(req, resp, "exchange");
		}
	}
	
	// 외화 계좌 해지 처리
	private void close(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			fxService.closeForeignAccount(getMemberId(req),
					parseId(req.getParameter("accountId"), "해지할 외화 계좌를 선택해주세요."), req.getParameter("pin"));
			flash(req, "외화 계좌가 해지되었습니다.");
		} catch (BankException e) {
			// 환전 화면의 외화 계좌 영역에서 해지 -> 실패 메시지도 같은 화면으로
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/fx");
	}
	
	// 실시간 환율 (화면 전광판에서 fetch로 몇 초마다 호출 -> JSON으로 돌려줌)
	private void rates(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		List<ExchangeRateDTO> rates = fxService.getRates();

		// 시세는 계속 바뀜 -> 브라우저가 이전 응답을 저장해 두지 않게
		resp.setHeader("Cache-Control", "no-store");
		resp.setContentType("application/json; charset=UTF-8");

		// [{"code":"USD","label":"미국 달러","rate":"1380.1234","change":"1.2000","updatedAt":"2026-12-02T03:47:10"}, ...]
		StringBuilder sb = new StringBuilder("[");
		for (int i = 0; i < rates.size(); i++) {
			ExchangeRateDTO r = rates.get(i);
			if (i > 0) sb.append(",");

			sb.append("{\"code\":\"").append(r.getCurrency().name()).append("\"")
				.append(",\"label\":\"").append(r.getCurrency().getLabel()).append("\"")
				.append(",\"rate\":\"").append(r.getExchangeRate().toPlainString()).append("\"")
				.append(",\"change\":\"").append(r.getChange().toPlainString()).append("\"")
				.append(",\"updatedAt\":\"").append(r.getUpdatedAt()).append("\"}");
		}
		sb.append("]");

		resp.getWriter().write(sb.toString());
	}

	// 환율·환전 화면 (tab : exchange / history) -> 환율 + 내 원화 계좌 + 외화 계좌 + 환전 내역
	private void showIndex(HttpServletRequest req, HttpServletResponse resp, String tab) throws ServletException, IOException {
		String memberId = getMemberId(req);

		req.setAttribute("tab", "history".equals(tab) ? "history" : "exchange");
		req.setAttribute("rates", fxService.getRates());
		req.setAttribute("accounts", accountService.getWonAccounts(memberId));
		req.setAttribute("foreignAccounts", fxService.getForeignAccounts(memberId));
		req.setAttribute("histories", fxService.getHistories(memberId));
		forward(req, resp, "fx/exchange");
	}

	// 실패 시 입력값 유지 (비밀번호 제외)
	private void keepInput(HttpServletRequest req) {
		req.setAttribute("accountId", req.getParameter("accountId"));
		req.setAttribute("currency", req.getParameter("currency"));
		req.setAttribute("type", req.getParameter("type"));
		req.setAttribute("amount", trim(req.getParameter("amount")));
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