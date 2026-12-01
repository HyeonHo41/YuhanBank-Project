package bank.maintenance.controller;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

import bank.common.exception.BankException;
import bank.maintenance.service.MaintenanceService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
// 관리자 점검 일정 관리 (/admin 아래라 LoginFilter가 관리자만 통과시킴)
@WebServlet("/admin/maintenance/*")
public class MaintenanceController extends HttpServlet {

	private final MaintenanceService maintenanceService = new MaintenanceService();

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
			showList(req, resp);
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
		case "/add":
			add(req, resp);
			break;
		case "/end":
			endNow(req, resp);
			break;
		case "/delete":
			delete(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 점검 일정 등록 처리
	private void add(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			maintenanceService.add(parseDateTime(req.getParameter("startTime")),
					parseDateTime(req.getParameter("endTime")), trim(req.getParameter("description")));
			flash(req, "ok", "점검 일정을 등록했습니다.");
			resp.sendRedirect(req.getContextPath() + "/admin/maintenance");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			req.setAttribute("startTime", trim(req.getParameter("startTime")));
			req.setAttribute("endTime", trim(req.getParameter("endTime")));
			req.setAttribute("description", trim(req.getParameter("description")));
			showList(req, resp);
		}
	}

	// 지금 바로 점검 종료 처리
	private void endNow(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			maintenanceService.endNow(parseId(req.getParameter("maintenanceId")));
			flash(req, "ok", "점검을 종료했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/admin/maintenance");
	}

	// 예정 점검 삭제 처리
	private void delete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			maintenanceService.delete(parseId(req.getParameter("maintenanceId")));
			flash(req, "ok", "점검 일정을 삭제했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/admin/maintenance");
	}

	// 점검 일정 화면
	private void showList(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		req.setAttribute("list", maintenanceService.getList());
		req.getRequestDispatcher("/WEB-INF/views/admin/maintenance.jsp").forward(req, resp);
	}

	// redirect 뒤 화면에 한 번 보여 줄 메시지 (header.jspf에서 꺼내고 지움)
	private void flash(HttpServletRequest req, String kind, String message) {
		HttpSession session = req.getSession();
		session.setAttribute("flashKind", kind);
		session.setAttribute("flash", message);
	}

	// 번호(PK) 파라미터 -> long
	private long parseId(String value) {
		value = trim(value);
		if (value == null || !value.matches("\\d{1,18}")) {
			throw new BankException("점검을 선택해주세요.");
		}
		return Long.parseLong(value);
	}

	// datetime-local 값 -> LocalDateTime (비어 있으면 null)
	private LocalDateTime parseDateTime(String value) {
		value = trim(value);
		if (value == null) return null;
		try {
			return LocalDateTime.parse(value);
		} catch (DateTimeParseException e) {
			throw new BankException("시각 형식이 올바르지 않습니다.");
		}
	}

	private String trim(String value) {
		if (value == null) return null;
		value = value.trim();
		return value.isEmpty() ? null : value;
	}
}
