package bank.member.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import bank.common.exception.BankException;
import bank.member.dto.LoginUser;
import bank.member.dto.MemberDTO;
import bank.member.service.MemberService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;



//현호작성
@WebServlet("/member/*")  // member 시작 경로 다 받은 다음 -> switch로 분기처리 
public class MemberController extends HttpServlet{
	
	private final MemberService memberService = new MemberService();
	
	@Override //Get요청 Read처리
	protected void doGet(HttpServletRequest req,
			HttpServletResponse resp) throws ServletException, IOException {
		
		String path = req.getPathInfo();
		
		// 잘못된 경로 처리
		if (path == null) path = "/";
		
		switch (path) {
		case "/login":  //로그인
			forward(req, resp, "member/login");
			break;
		case "/join":
			forward(req, resp, "member/join");
			break;
		case "/mypage":  
			mypage(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		
		}
	}
	


	@Override //Create, Update, Delete 요청 처리
	protected void doPost(HttpServletRequest req,
			HttpServletResponse resp) throws ServletException, IOException {
		
		String path = req.getPathInfo();
		// 잘못된 경로 처리
		if (path == null) path = "/";
		
		switch (path) {
		case "/login":
			login(req, resp);
			break;
		case "/logout": 
			logout(req, resp);
			break;
		case "/join":
			join(req, resp);
			break;
		case "/update": 
			update(req, resp);
			break;
		case "/password":
			changePassword(req, resp);
			break;
		case "/withdraw":
			withdraw(req, resp);
			break;
		default:
			
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}
	
	
	
	
	// 회원가입 처리
	private void join(HttpServletRequest req,
			HttpServletResponse resp) throws ServletException, IOException {
		MemberDTO dto = new MemberDTO();
		
		dto.setMemberId(trim(req.getParameter("memberId")));
		dto.setMemberPw(req.getParameter("memberPw"));          //
		dto.setMemberName(trim(req.getParameter("memberName")));
		dto.setPhone(trim(req.getParameter("phone")));
		dto.setEmail(trim(req.getParameter("email")));
		String memberPw2 = req.getParameter("memberPw2");

		try {
			dto.setBirthDate(parseDate(req.getParameter("birthDate")));
			
			memberService.join(dto, memberPw2);
			resp.sendRedirect(req.getContextPath() + "/member/login?joined=1");
			
		} catch (BankException e) {
			dto.setMemberPw(null);
			req.setAttribute("error", e.getMessage());
			req.setAttribute("member", dto);
			
			forward(req, resp, "member/join");
			
		}
		
	}
	


	// 로그인 처리
	private void login(HttpServletRequest req,
			HttpServletResponse resp) throws ServletException, IOException {
		String memberId = req.getParameter("memberId");
		String memberPw = req.getParameter("memberPw");
		
		try {
			LoginUser loginUser = memberService.login(memberId, memberPw);
			
			// 세션 없을 경우 만들고 로그인 후 세션 ID 교체
			req.getSession();
			req.changeSessionId();
			
			HttpSession session = req.getSession();
			session.setAttribute("loginUser", loginUser);
			
			// 로그인 성공 -> main화면으로 리다이렉트
			resp.sendRedirect(req.getContextPath() + "/main");
			
		} catch (BankException e) {
			req.setAttribute("error", e.getMessage()); 
			req.setAttribute("memberId", memberId);
			forward(req, resp, "member/login");
		} 
		
	}
	// 로그아웃 처리
	private void logout(HttpServletRequest req,
			HttpServletResponse resp) throws ServletException, IOException {
		
		HttpSession session = req.getSession(false);
		if (session != null) {
			// 세션 전부 삭제
			session.invalidate();
		}
		resp.sendRedirect(req.getContextPath() + "/member/login");
	}
	
	private String trim(String value) {
		if (value == null) return null;
		value = value.trim();
		return value.isEmpty() ? null : value;
	}
	
	
	private LocalDate parseDate(String value) {
		value = trim(value);
		if (value == null) return null;
		try {
			return LocalDate.parse(value);
		} catch (DateTimeParseException e) {
			throw new BankException("생년월일 형식이 올바르지 않습니다.");
		}
	}
	
	// 마이페이지 처리
	private void mypage(HttpServletRequest req,
			HttpServletResponse resp) throws ServletException, IOException {

		LoginUser loginUser = getLoginUser(req);
		
		try {
			req.setAttribute("member", memberService.getMyInfo(loginUser.getMemberId()));
		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
		}
		forward(req, resp, "member/mypage");
	}
	
	// 내 정보 수정 처리
	private void update(HttpServletRequest req,
			HttpServletResponse resp) throws ServletException, IOException {
		LoginUser loginUser = getLoginUser(req);
		
		MemberDTO dto = new MemberDTO();
		dto.setMemberName(trim(req.getParameter("memberName")));
		dto.setPhone(trim(req.getParameter("phone")));
		dto.setEmail(trim(req.getParameter("email")));
		
		try {
			dto.setBirthDate(parseDate(req.getParameter("birthDate")));
			
			LoginUser updated = memberService.updateInfo(loginUser, dto);
			
			req.getSession().setAttribute("loginUser", updated);
			resp.sendRedirect(req.getContextPath() + "/member/mypage?updated=1");
			
		} catch (BankException e) {
			dto.setMemberId(loginUser.getMemberId());
			req.setAttribute("error", e.getMessage());
			req.setAttribute("member", dto);
			forward(req, resp, "member/mypage");
		}
	}
	
	// 비밀번호 변경 처리
	private void changePassword(HttpServletRequest req,
			HttpServletResponse resp) throws ServletException, IOException {
		LoginUser loginUser = getLoginUser(req);
		
		String currentPw = req.getParameter("currentPw");
		String newPw = req.getParameter("newPw");
		String newPw2 = req.getParameter("newPw2");
		
		try {
			memberService.changePassword(loginUser, currentPw, newPw, newPw2);
			
			// 비밀번호 변경 후 세션 ID 교체
			req.changeSessionId();
			resp.sendRedirect(req.getContextPath() + "/member/mypage?pwChanged=1");
			
		} catch (BankException e) {
			req.setAttribute("pwError", e.getMessage());
			mypage(req, resp);
		}
	}


	// 회원 탈퇴 처리
	private void withdraw(HttpServletRequest req,
			HttpServletResponse resp) throws ServletException, IOException {
		LoginUser loginUser = getLoginUser(req);

		try {
			memberService.withdraw(loginUser, req.getParameter("memberPw"), req.getParameter("otp"));

			// 세션 전부 삭제 -> 새 세션에 안내 메시지만 담아 로그인 화면으로
			req.getSession().invalidate();
			HttpSession session = req.getSession(true);
			session.setAttribute("flashKind", "ok");
			session.setAttribute("flash", "탈퇴가 완료되었습니다. 그동안 이용해 주셔서 감사합니다.");
			resp.sendRedirect(req.getContextPath() + "/member/login");

		} catch (BankException e) {
			req.setAttribute("withdrawError", e.getMessage());
			mypage(req, resp);
		}
	}

	// 세션에서 로그인 정보 꺼내기 (없으면 null)
	private LoginUser getLoginUser(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		return (session == null) ? null : (LoginUser) session.getAttribute("loginUser");
	}

	private void forward(HttpServletRequest req, HttpServletResponse resp, String view) 
			throws ServletException, IOException {
		req.getRequestDispatcher("/WEB-INF/views/" + view + ".jsp").forward(req, resp);		
	}

}
