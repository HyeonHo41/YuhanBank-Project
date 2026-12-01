package bank.common.filter;

import java.io.IOException;

import bank.maintenance.service.MaintenanceState;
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

// 현호작성
// 점검 중 거래 차단 -> 돈이 움직이는 주소로 POST가 오면 처리하지 않고 점검 안내 화면 (조회 GET·관리자는 통과)
@WebFilter("/*")
public class MaintenanceFilter implements Filter {

	// 돈이 움직이는 기능의 주소
	private static final String[] MONEY_PATHS = {
		"/account/", "/gift/", "/card/", "/schedule/", "/savings/", "/loan/", "/fx/", "/metal/", "/sub/"
	};

	@Override
	public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
			throws IOException, ServletException {
		HttpServletRequest req = (HttpServletRequest) request;
		HttpServletResponse resp = (HttpServletResponse) response;

		if (MaintenanceState.isActive() && "POST".equals(req.getMethod())) {
			String path = req.getRequestURI().substring(req.getContextPath().length());
			if (!isAdmin(req) && isMoneyPath(path)) {
				resp.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
				req.getRequestDispatcher("/WEB-INF/views/common/maintenance.jsp").forward(req, resp);
				return;
			}
		}
		chain.doFilter(request, response);
	}

	// 로그인한 관리자인지 (필터 순서와 상관없이 세션에서 직접 확인)
	private boolean isAdmin(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		LoginUser loginUser = (session == null) ? null : (LoginUser) session.getAttribute("loginUser");
		return loginUser != null && loginUser.isAdmin();
	}

	private boolean isMoneyPath(String path) {
		for (String p : MONEY_PATHS) {
			if (path.startsWith(p)) {
				return true;
			}
		}
		return false;
	}
}
