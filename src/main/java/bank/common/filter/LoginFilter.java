package bank.common.filter;

import java.io.IOException;

import bank.member.dto.LoginUser;
import bank.security.service.AutoLogoutWatcher;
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
			if (isAjax(path)) {
				resp.sendError(HttpServletResponse.SC_UNAUTHORIZED);
			} else {
				resp.sendRedirect(req.getContextPath() + "/member/login");
			}
			return;
		}

		// 자동 로그아웃 : 감시 스레드가 돌기 전이라도 10분이 지났으면 바로 끊음
		if (AutoLogoutWatcher.isExpired(session)) {
			session.invalidate();
			if (isAjax(path)) {
				resp.sendError(HttpServletResponse.SC_UNAUTHORIZED);
			} else {
				HttpSession newSession = req.getSession(true);
				newSession.setAttribute("flashKind", "error");
				newSession.setAttribute("flash", "오랫동안 사용하지 않아 자동 로그아웃되었습니다. 다시 로그인해주세요.");
				resp.sendRedirect(req.getContextPath() + "/member/login");
			}
			return;
		}

		// 남은 시간만 묻는 요청은 활동으로 치지 않음 (화면이 주기적으로 물어봐서)
		if (!path.endsWith("/remaining") && !path.equals("/fx/rates") && !path.equals("/metal/prices")) {
			AutoLogoutWatcher.touch(session);
		} // 12/02 17:43 /metal/prices  추가
		
		// 관리자 권한체크
		if ((path.equals("/admin") || path.startsWith("/admin/")) && !loginUser.isAdmin()) {
			resp.sendError(HttpServletResponse.SC_FORBIDDEN);
			return;
		}

		chain.doFilter(request, response);
	}

	// 화면에서 fetch로 부르는 주소 (로그인 화면으로 보내지 않고 401만 응답)
	private boolean isAjax(String path) {
		return path.startsWith("/session/") || path.startsWith("/otp/") || path.equals("/account/receiver")
				|| path.equals("/fx/rates") || path.equals("/metal/prices") || path.equals("/loan/progress");
	} // 12/02 17:43 /fx/rates - /loan/profress 추가

	// 로그인 없이 들어갈 수 있는 주소
	private boolean isPublic(String path) {
		return path.equals("/") || path.equals("/index.jsp")
				|| path.equals("/member/login") || path.equals("/member/join")
				|| path.equals("/member/logout")
				|| path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/images/")
				|| path.equals("/favicon.ico");
	}
}