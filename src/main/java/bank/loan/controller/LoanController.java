package bank.loan.controller;

import java.io.IOException;
import java.math.BigDecimal;

import bank.common.util.MoneyUtil;
import bank.loan.dto.LoanDTO;
import bank.account.service.AccountService;
import bank.common.exception.BankException;
import bank.loan.service.LoanService;
import bank.member.dto.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

// 성현작성
@WebServlet("/loan/*")
public class LoanController extends HttpServlet {

	private final LoanService loanService = new LoanService();
	private final AccountService accountService = new AccountService();

	@Override
	protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {

		String path = req.getPathInfo();
		if (path == null) path = "/";

		switch (path) {
		case "/":
			showIndex(req, resp, req.getParameter("tab"));
			break;
		case "/progress":
			progress(req, resp);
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
		case "/apply":
			apply(req, resp);
			break;
		case "/repay":
			repay(req, resp);
			break;
		default:
			resp.sendError(HttpServletResponse.SC_NOT_FOUND);
		}
	}

	// 대출 신청 처리 -> 심사 중으로 기록하고 내 대출 탭으로 (진행 바가 몇 초마다 갱신)
	private void apply(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
		try {
			loanService.apply(getMemberId(req), parseId(req.getParameter("accountId"), "대출금을 받을 원화 계좌를 선택해주세요."),
					req.getParameter("pin"), req.getParameter("amount"));

			flash(req, "대출이 신청되었습니다. 심사가 진행 중이며 결과는 잠시 후 내 대출에 표시됩니다.");
			resp.sendRedirect(req.getContextPath() + "/loan");

		} catch (BankException e) {
			req.setAttribute("error", e.getMessage());
			keepInput(req);
			showIndex(req, resp, "apply");
		}
	}

	// 원금 상환 처리 (내 대출 목록의 대출마다 있는 상환 칸에서 요청)
	private void repay(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		try {
			BigDecimal left = loanService.repay(getMemberId(req), parseId(req.getParameter("loanId"), "상환할 대출을 선택해주세요."),
					req.getParameter("pin"), req.getParameter("amount"));

			if (left.signum() == 0) {
				flash(req, "대출 상환이 완료되었습니다.");
			} else {
				flash(req, MoneyUtil.won(MoneyUtil.parseWon(req.getParameter("amount")))
						+ " 상환되었습니다. 남은 원금: " + MoneyUtil.won(left));
			}
		} catch (BankException e) {
			// 목록 화면에서 상환 -> 실패 메시지도 목록으로
			flash(req, "error", e.getMessage());
		}
		resp.sendRedirect(req.getContextPath() + "/loan");
	}

	// 심사 진행률 (화면 진행 바에서 fetch로 몇 초마다 호출 -> JSON으로 돌려줌)
	private void progress(HttpServletRequest req, HttpServletResponse resp) throws IOException {
		resp.setHeader("Cache-Control", "no-store");

		try {
			LoanDTO loan = loanService.getProgress(getMemberId(req), parseId(req.getParameter("loanId"), "대출을 선택해주세요."));

			// {"status":"WAIT","label":"심사 중","progress":40,"rate":"0.00","rejectReason":null}
			resp.setContentType("application/json; charset=UTF-8");
			resp.getWriter().write("{\"status\":\"" + loan.getStatus().name() + "\""
					+ ",\"label\":\"" + loan.getStatus().getLabel() + "\""
					+ ",\"progress\":" + loan.getProgress()
					+ ",\"rate\":\"" + loan.getInterestRate().toPlainString() + "\""
					+ ",\"rejectReason\":" + jsonText(loan.getRejectReason()) + "}");

		} catch (BankException e) {
			// 남의 대출·잘못된 번호 -> 글자만 돌려줌 (팀 /account/receiver 방식)
			resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			resp.setContentType("text/plain; charset=UTF-8");
			resp.getWriter().write(e.getMessage());
		}
	}
	
	// 대출 화면 (tab : list / apply) -> 내 대출 + 원화 계좌 (+ 대출을 고르면 그 대출의 이자 납부 내역)
	private void showIndex(HttpServletRequest req, HttpServletResponse resp, String tab) throws ServletException, IOException {
		String memberId = getMemberId(req);

		req.setAttribute("tab", "apply".equals(tab) ? "apply" : "list");
		req.setAttribute("loans", loanService.getLoans(memberId));
		req.setAttribute("accounts", accountService.getWonAccounts(memberId));

		// ?loanId= 가 있으면 그 대출의 이자 납부 내역도 같이
		String loanParam = trim(req.getParameter("loanId"));
		if (loanParam != null) {
			try {
				long loanId = parseId(loanParam, "대출을 선택해주세요.");
				req.setAttribute("selectedId", loanId);
				req.setAttribute("payments", loanService.getPayments(memberId, loanId));
			} catch (BankException e) {
				req.setAttribute("error", e.getMessage());
			}
		}
		forward(req, resp, "loan/manage");
	}
	
	// 실패 시 입력값 유지 (비밀번호 제외)
	private void keepInput(HttpServletRequest req) {
		req.setAttribute("accountId", req.getParameter("accountId"));
		req.setAttribute("amount", trim(req.getParameter("amount")));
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

	// JSON 문자열 값 (null 이면 null, 따옴표·역슬래시·줄바꿈은 escape)
	private String jsonText(String value) {
		if (value == null) return "null";
		return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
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