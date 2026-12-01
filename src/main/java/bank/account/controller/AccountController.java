package bank.account.controller;

import java.io.IOException;
import bank.account.service.AccountService;
import bank.account.service.MoneyCore;
import bank.common.exception.BankException;
import bank.member.dto.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/account/*")
public class AccountController extends HttpServlet {
    private final AccountService accountService = new AccountService();
    private final MoneyCore moneyCore = new MoneyCore();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!checkLogin(req, resp)) return;
        String path = req.getPathInfo();
        if (path == null) path = "/list";
        try {
            String memberId = BankWeb.memberId(req);
            switch (path) {
                case "/list":
                    req.setAttribute("data", accountService.accounts(memberId));
                    break;
                case "/balance":
                    req.setAttribute("data", moneyCore.balance(memberId, BankRequest.id(req, "accountId")));
                    break;
                case "/history":
                    req.setAttribute("data", moneyCore.records(memberId, BankRequest.id(req, "accountId")));
                    break;
                default:
                    resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
            }
            req.setAttribute("csrfToken", BankWeb.csrfToken(req));
            BankRequest.loadMessage(req);
            forward(req, resp, "account" + path);
        } catch (BankException e) {
            showError(req, resp, e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!checkLogin(req, resp)) return;
        String path = req.getPathInfo();
        if (path == null) path = "/";
        try {
            String memberId = BankWeb.memberId(req);
            BankWeb.requireCsrf(req);
            String message;
            switch (path) {
                case "/open":
                    message = "개설된 계좌번호: " + accountService.createAccount(memberId,
                            BankRequest.value(req, "pin"), BankRequest.value(req, "type"));
                    break;
                case "/close":
                    close(req, memberId);
                    message = "계좌 해지가 완료되었습니다.";
                    break;
                case "/deposit":
                    message = "입금 완료. 현재 잔액: " + moneyCore.deposit(memberId,
                            AccountRequest.ownAccount(req, memberId, "accountId"),
                            BankRequest.decimal(req, "amount"));
                    break;
                case "/withdraw":
                    message = withdraw(req, memberId);
                    break;
                case "/transfer":
                    transfer(req, memberId);
                    message = "계좌이체가 완료되었습니다.";
                    break;
                default:
                    resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
            }
            BankRequest.message(req, message);
            resp.sendRedirect(req.getContextPath() + "/account/list");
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
            req.setAttribute("data", accountService.accounts(BankWeb.memberId(req)));
            forward(req, resp, "account/list");
        }
    }

    // 계좌 해지 처리.
    private void close(HttpServletRequest req, String memberId) {
        long id = AccountRequest.ownAccount(req, memberId, "accountId");
        AccountRequest.pin(req, memberId, id, "pin");
        accountService.closeAccount(memberId, id);
    }

    // 출금 처리.
    private String withdraw(HttpServletRequest req, String memberId) {
        long id = AccountRequest.ownAccount(req, memberId, "accountId");
        AccountRequest.pin(req, memberId, id, "pin");
        return "출금 완료. 현재 잔액: " + moneyCore.withdraw(memberId, id,
                BankRequest.decimal(req, "amount"));
    }

    // 계좌이체 처리.
    private void transfer(HttpServletRequest req, String memberId) {
        long id = AccountRequest.ownAccount(req, memberId, "fromId");
        AccountRequest.pin(req, memberId, id, "pin");
        moneyCore.transfer(memberId, id, AccountRequest.recipient(req),
                BankRequest.decimal(req, "amount"));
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
