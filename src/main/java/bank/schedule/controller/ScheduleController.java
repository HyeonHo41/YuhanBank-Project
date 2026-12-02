package bank.schedule.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

import bank.account.service.AccountService;
import bank.common.exception.BankException;
import bank.member.dto.LoginUser;
import bank.schedule.service.ScheduleService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
@WebServlet("/schedule/*")
public class ScheduleController extends HttpServlet {

	private final ScheduleService scheduleService = new ScheduleService();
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
		case "/reserve":
			reserve(req, resp);
			break;
		case "/reserve-cancel":
			cancelReserve(req, resp);
			break;
		case "/auto":
			registerAuto(req, resp);
			break;
		case "/auto-stop":
			stopAuto(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 예약이체 등록 처리
	private void reserve(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			scheduleService.reserve(getMemberId(req), parseId(req.getParameter("accountId"), "계좌를 선택해주세요."),
					req.getParameter("pin"), trim(req.getParameter("toNumber")), req.getParameter("amount"),
					parseDateTime(req.getParameter("reserveDate")));

			flash(req, "예약이체가 등록되었습니다. 정한 시각에 자동으로 실행됩니다.");
			resp.sendRedirect(req.getContextPath() + "/schedule?tab=reserve");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			keepInput(req);
			showIndex(req, resp, "reserve");
		}
	}

	// 예약이체 취소 처리
	private void cancelReserve(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			scheduleService.cancelReserve(getMemberId(req), parseId(req.getParameter("reserveId"), "예약을 선택해주세요."));
			flash(req, "예약이체를 취소했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/schedule?tab=reserve");
	}

	// 자동이체 등록 처리
	private void registerAuto(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			scheduleService.registerAuto(getMemberId(req), parseId(req.getParameter("accountId"), "계좌를 선택해주세요."),
					req.getParameter("pin"), trim(req.getParameter("toNumber")), req.getParameter("amount"),
					req.getParameter("cycle"), parseDate(req.getParameter("endDate")));

			flash(req, "자동이체가 등록되었습니다.");
			resp.sendRedirect(req.getContextPath() + "/schedule?tab=auto");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			keepInput(req);
			req.setAttribute("cycle", req.getParameter("cycle"));
			req.setAttribute("endDate", trim(req.getParameter("endDate")));
			showIndex(req, resp, "auto");
		}
	}

	// 자동이체 해지 처리
	private void stopAuto(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			scheduleService.stopAuto(getMemberId(req), parseId(req.getParameter("autoId"), "자동이체를 선택해주세요."));
			flash(req, "자동이체를 해지했습니다.");
		} catch (BankException e) {
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/schedule?tab=auto");
	}

	// 예약·자동이체 화면 (tab : reserve / auto) -> 내 원화 계좌 + 예약 목록 + 자동이체 목록
	private void showIndex(HttpServletRequest req, HttpServletResponse resp, String tab) throws ServletException, IOException {
		String memberId = getMemberId(req);

		req.setAttribute("tab", "auto".equals(tab) ? "auto" : "reserve");
		req.setAttribute("accounts", accountService.getWonAccounts(memberId));
		req.setAttribute("reserves", scheduleService.getReserves(memberId));
		req.setAttribute("autos", scheduleService.getAutos(memberId));
		forward(req, resp, "schedule/scheduledTransfer");
	}

	// 실패 시 입력값 유지 (비밀번호 제외)
	private void keepInput(HttpServletRequest req) {
		req.setAttribute("accountId", req.getParameter("accountId"));
		req.setAttribute("toNumber", trim(req.getParameter("toNumber")));
		req.setAttribute("amount", trim(req.getParameter("amount")));
		req.setAttribute("reserveDate", trim(req.getParameter("reserveDate")));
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

	// datetime-local 값 -> LocalDateTime (2026-12-02T15:30, 비어 있으면 null)
	private LocalDateTime parseDateTime(String value) {
		value = trim(value);
		if (value == null) return null;
		try {
			return LocalDateTime.parse(value);
		} catch (DateTimeParseException e) {
			throw new BankException("예약 시각 형식이 올바르지 않습니다.");
		}
	}

	// 날짜 파라미터 -> LocalDate (비어 있으면 null = 종료일 없음)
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