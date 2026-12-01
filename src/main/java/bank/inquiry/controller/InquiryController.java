package bank.inquiry.controller;

import java.io.IOException;

import bank.common.exception.BankException;
import bank.inquiry.service.InquiryService;
import bank.member.dto.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
// 회원 1:1 문의 (답변 등록은 관리자 화면에서)
@WebServlet("/inquiry/*")
public class InquiryController extends HttpServlet {

	private final InquiryService inquiryService = new InquiryService();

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
		case "/write":
			write(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 문의 작성 처리
	private void write(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		String title = req.getParameter("title");
		String content = req.getParameter("content");

		try {
			inquiryService.write(getMemberId(req), title, content);

			HttpSession session = req.getSession();
			session.setAttribute("flashKind", "ok");
			session.setAttribute("flash", "문의가 등록되었습니다. 답변이 달리면 알림으로 알려드립니다.");
			resp.sendRedirect(req.getContextPath() + "/inquiry");

		} catch (BankException e) {
			// 쓰던 내용은 다시 채워 줌
			req.setAttribute("error", e.getMessage());
			req.setAttribute("title", title);
			req.setAttribute("content", content);
			showList(req, resp);
		}
	}

	// 내 문의 목록 + 작성 폼
	private void showList(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		req.setAttribute("list", inquiryService.getMyList(getMemberId(req)));
		req.getRequestDispatcher("/WEB-INF/views/inquiry/list.jsp").forward(req, resp);
	}

	// 로그인한 회원 아이디 (LoginFilter가 로그인 확인을 마친 뒤라 null 아님)
	private String getMemberId(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		return ((LoginUser) session.getAttribute("loginUser")).getMemberId();
	}
}
