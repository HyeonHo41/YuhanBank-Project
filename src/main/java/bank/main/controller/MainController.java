package bank.main.controller;

import java.io.IOException;
import java.util.List;

import bank.account.dto.AccountDTO;
import bank.account.service.AccountService;
import bank.fx.service.FxService;
import bank.main.service.MainService;
import bank.metal.service.MetalService;
import bank.member.dto.LoginUser;
import bank.notice.service.Notifier;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 현호작성
// 로그인 후 첫 화면 (관리자는 관리자 메인으로)
@WebServlet("/main")
public class MainController extends HttpServlet {

	private static final int RECENT_SIZE = 5;   // 최근 거래 몇 건 보여 줄지

	private final MainService mainService = new MainService();
	private final AccountService accountService = new AccountService();
	private final FxService fxService = new FxService();
	private final MetalService metalService = new MetalService();

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		LoginUser loginUser = getLoginUser(req);

		if (loginUser.isAdmin()) {
			resp.sendRedirect(req.getContextPath() + "/admin");
			return;
		}

		String memberId = loginUser.getMemberId();
		List<AccountDTO> accounts = accountService.getMyAccounts(memberId);

		req.setAttribute("accounts", accounts);
		req.setAttribute("total", mainService.getWonTotal(accounts));
		req.setAttribute("recent", mainService.getRecentTransactions(memberId, RECENT_SIZE));
		req.setAttribute("savingsCount", mainService.countActiveSavings(memberId));
		req.setAttribute("depositCount", mainService.countActiveDeposits(memberId));
		req.setAttribute("cardCount", mainService.countCards(memberId));
		req.setAttribute("unread", Notifier.unreadCount(memberId));
		req.setAttribute("rates", fxService.getRates());
		req.setAttribute("prices", metalService.getPrices());

		req.getRequestDispatcher("/WEB-INF/views/main.jsp").forward(req, resp);
	}

	// 세션에서 로그인 정보 꺼내기 (LoginFilter가 로그인 확인을 마친 뒤라 null 아님)
	private LoginUser getLoginUser(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		return (LoginUser) session.getAttribute("loginUser");
	}
}
