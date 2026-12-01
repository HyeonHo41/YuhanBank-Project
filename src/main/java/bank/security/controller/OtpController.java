package bank.security.controller;

import java.io.IOException;

import bank.member.dto.LoginUser;
import bank.security.dto.OtpPurpose;
import bank.security.service.OtpManager;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
// 화면에서 fetch로 호출 -> JSON 글자만 돌려줌 (OTP 발급 · 남은 시간)
@WebServlet("/otp/*")
public class OtpController extends HttpServlet {

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/remaining":
			remaining(req, resp);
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
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 인증번호 발급 -> {"code":"123456","seconds":30}
	private void issue(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		OtpPurpose purpose = parsePurpose(req.getParameter("purpose"));
		if (purpose == null) {
			writeJson(resp, HttpServletResponse.SC_BAD_REQUEST, "{\"error\":\"잘못된 요청입니다.\"}");
			return;
		}
		String memberId = getMemberId(req);
		// 알림함이 아직 없어서 시연용으로 화면에도 번호를 보여 줌
		String code = OtpManager.issue(memberId, purpose);
		writeJson(resp, HttpServletResponse.SC_OK,
				"{\"code\":\"" + code + "\",\"seconds\":" + OtpManager.remaining(memberId) + "}");
	}

	// 남은 시간 -> {"seconds":12}
	private void remaining(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		writeJson(resp, HttpServletResponse.SC_OK, "{\"seconds\":" + OtpManager.remaining(getMemberId(req)) + "}");
	}

	// 화면 값 -> 용도 (잘못된 값이면 null)
	private OtpPurpose parsePurpose(String value) {
		try {
			return OtpPurpose.valueOf(value);
		} catch (IllegalArgumentException | NullPointerException e) {
			return null;
		}
	}

	private void writeJson(HttpServletResponse resp, int status, String json) throws IOException {
		resp.setStatus(status);
		resp.setContentType("application/json; charset=UTF-8");
		resp.getWriter().write(json);
	}

	// 로그인한 회원 아이디 (LoginFilter가 로그인 확인을 마친 뒤라 null 아님)
	private String getMemberId(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		return ((LoginUser) session.getAttribute("loginUser")).getMemberId();
	}
}
