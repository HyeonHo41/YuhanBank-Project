package bank.card.controller;

import java.io.IOException;
import java.math.BigDecimal;
import bank.account.controller.AccountRequest;
import bank.account.controller.BankRequest;
import bank.account.controller.BankWeb;
import bank.account.service.MoneyCore;
import bank.card.service.CardService;
import bank.common.exception.BankException;
import bank.member.dto.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/card/*")
public class CardController extends HttpServlet {
    private final CardService cardService = new CardService(new MoneyCore());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!checkLogin(req, resp)) return;
        if (!"/list".equals(req.getPathInfo())) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            req.setAttribute("data", cardService.cards(BankWeb.memberId(req)));
            req.setAttribute("csrfToken", BankWeb.csrfToken(req));
            BankRequest.loadMessage(req);
            forward(req, resp, "card/list");
        } catch (BankException e) {
            showError(req, resp, e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!checkLogin(req, resp)) return;
        if (!"/issue".equals(req.getPathInfo())) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            String memberId = BankWeb.memberId(req);
            BankWeb.requireCsrf(req);
            long accountId = AccountRequest.ownAccount(req, memberId, "accountId");
            AccountRequest.pin(req, memberId, accountId, "accountPin");
            String rawLimit = req.getParameter("limit");
            BigDecimal limit = rawLimit == null || rawLimit.isBlank()
                    ? new BigDecimal("1000000") : BankRequest.decimal(req, "limit");
            String cardNumber = cardService.issue(memberId, accountId,
                    BankRequest.value(req, "cardPin"), limit);
            BankRequest.message(req, "발급된 카드번호: " + cardNumber);
            resp.sendRedirect(req.getContextPath() + "/card/list");
        } catch (SecurityException e) {
            resp.setStatus(403);
            req.setAttribute("error", e.getMessage());
            forward(req, resp, "bank/error");
        } catch (BankException e) {
            if (e.getCause() != null) {
                showError(req, resp, e);
                return;
            }
            req.setAttribute("error", e.getMessage());
            req.setAttribute("csrfToken", BankWeb.csrfToken(req));
            req.setAttribute("data", cardService.cards(BankWeb.memberId(req)));
            forward(req, resp, "card/list");
        }
    }

    // 로그인 상태 확인.
    private boolean checkLogin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        if (session == null || !(session.getAttribute("loginUser") instanceof LoginUser)) {
            resp.sendRedirect(req.getContextPath() + "/member/login");
            return false;
        }
        return true;
    }

    // JSP 화면 이동.
    private void forward(HttpServletRequest req, HttpServletResponse resp, String view)
            throws ServletException, IOException {
        resp.setHeader("Cache-Control", "no-store");
        req.getRequestDispatcher("/WEB-INF/views/" + view + ".jsp").forward(req, resp);
    }

    // 조회 오류 처리.
    private void showError(HttpServletRequest req, HttpServletResponse resp, BankException e)
            throws ServletException, IOException {
        if (e.getCause() != null) {
            req.getServletContext().log("은행 서비스 오류", e);
            resp.setStatus(500);
            req.setAttribute("error", "서버 오류가 발생했습니다.");
        } else {
            resp.setStatus(400);
            req.setAttribute("error", e.getMessage());
        }
        forward(req, resp, "bank/error");
    }
}
