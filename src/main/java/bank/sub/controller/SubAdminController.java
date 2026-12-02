package bank.sub.controller;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

import jakarta.servlet.http.HttpSession;
import bank.common.exception.BankException;
import bank.sub.service.SubService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 성현작성
// 관리자 청약 회차 관리 (/admin/sub -> 팀 LoginFilter 가 관리자만 들여보냄)
@WebServlet("/admin/sub/*")
public class SubAdminController extends HttpServlet {

	private final SubService subService = new SubService();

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
		case "/register":
			register(req, resp);
			break;
		case "/cancel":
			cancel(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}
	
	// 회차 등록 처리 -> 발표 시각에 자동 추첨
	private void register(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			subService.registerDraw(trim(req.getParameter("drawName")), parseDateTime(req.getParameter("drawDate")),
					req.getParameter("minPaid"), req.getParameter("winnerCount"));

			flash(req, "청약 회차가 등록되었습니다. 발표 시각에 자동으로 추첨됩니다.");
			resp.sendRedirect(req.getContextPath() + "/admin/sub");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			keepInput(req);
			showIndex(req, resp);
		}
	}

	// 회차 취소 처리 (발표 전만)
	private void cancel(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			subService.cancelDraw(parseId(req.getParameter("drawId"), "취소할 회차를 선택해주세요."));
			flash(req, "청약 회차를 취소했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/admin/sub");
	}
	
	// 회차 관리 화면 -> 전체 회차 (+ 회차를 고르면 그 회차의 추첨 결과)
	private void showIndex(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		req.setAttribute("draws", subService.getDraws());

		// ?drawId= 가 있으면 그 회차의 추첨 결과도 같이
		String drawParam = trim(req.getParameter("drawId"));
		if (drawParam != null) {
			try {
				long drawId = parseId(drawParam, "회차를 선택해주세요.");
				req.setAttribute("selectedId", drawId);
				req.setAttribute("results", subService.getDrawResults(drawId));
			} catch (BankException e) {
				req.setAttribute("error", e.getMessage());
			}
		}
		forward(req, resp, "admin/sub");
	}
	
	// 실패 시 입력값 유지
	private void keepInput(HttpServletRequest req) {
		req.setAttribute("drawName", trim(req.getParameter("drawName")));
		req.setAttribute("drawDate", trim(req.getParameter("drawDate")));
		req.setAttribute("minPaid", trim(req.getParameter("minPaid")));
		req.setAttribute("winnerCount", trim(req.getParameter("winnerCount")));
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

	// datetime-local 값 -> LocalDateTime (2026-12-02T17:30, 비어 있으면 null)
	private LocalDateTime parseDateTime(String value) {
		value = trim(value);
		if (value == null) return null;
		try {
			return LocalDateTime.parse(value);
		} catch (DateTimeParseException e) {
			throw new BankException("발표 시각 형식이 올바르지 않습니다.");
		}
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