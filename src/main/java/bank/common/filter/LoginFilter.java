package bank.common.filter;

import java.io.IOException;

import bank.member.dto.LoginUser;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


//현호작성
@WebFilter("/*")
public class LoginFilter implements Filter {

	@Override
	public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
			throws IOException, ServletException {
		HttpServletRequest req = (HttpServletRequest) request;
		HttpServletResponse resp = (HttpServletResponse) response;

		String path = req.getRequestURI().substring(req.getContextPath().length());

		if (isPublic(path)) {
			chain.doFilter(request, response);
			return;
		}

		HttpSession session = req.getSession(false);
		LoginUser loginUser = (session == null) ? null : (LoginUser) session.getAttribute("loginUser");


		if (loginUser == null) {
			resp.sendRedirect(req.getContextPath() + "/member/login");
			return;
		}
		// 관리자 권한체크
		if ((path.equals("/admin") || path.startsWith("/admin/")) && !loginUser.isAdmin()) {
			resp.sendError(HttpServletResponse.SC_FORBIDDEN);
			return;
		}

		chain.doFilter(request, response);
	}

	// 로그인 없이 들어갈 수 있는 주소
	private boolean isPublic(String path) {
		return path.equals("/") || path.equals("/index.jsp")
				|| path.equals("/member/login") || path.equals("/member/join")
				|| path.equals("/member/logout")
				|| path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/images/")
				|| path.equals("/favicon.ico");
	}
}