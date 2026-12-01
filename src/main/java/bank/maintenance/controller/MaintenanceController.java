package bank.maintenance.controller;

import java.io.IOException;
import bank.account.controller.BankRequest;
import bank.account.controller.BankWeb;
import bank.common.exception.BankException;
import bank.maintenance.service.MaintenanceService;
import bank.member.dto.LoginUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/maintenance/*")
public class MaintenanceController extends HttpServlet {
    private final MaintenanceService maintenance = new MaintenanceService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!checkLogin(req, resp)) return;
        String path = req.getPathInfo();
        try {
            String memberId = BankWeb.memberId(req);
            if ("/status".equals(path)) {
                req.setAttribute("data", maintenance.isMaintenanceNow());
                forwardReady(req, resp, "maintenance/status");
            } else if ("/list".equals(path)) {
                BankWeb.requireAdmin(memberId);
                req.setAttribute("data", maintenance.schedules());
                forwardReady(req, resp, "maintenance/list");
            } else {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (BankException e) {
            showError(req, resp, e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if (!checkLogin(req, resp)) return;
        if (!"/register".equals(req.getPathInfo())) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            String memberId = BankWeb.memberId(req);
            BankWeb.requireAdmin(memberId);
            BankWeb.requireCsrf(req);
            long id = maintenance.register(memberId, BankRequest.dateTime(req, "start"),
                    BankRequest.dateTime(req, "end"), req.getParameter("description"));
            BankRequest.message(req, "점검 일정 등록 완료 (번호: " + id + ")");
            resp.sendRedirect(req.getContextPath() + "/maintenance/list");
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
            forward(req, resp, "maintenance/list");
        }
    }

    private void forwardReady(HttpServletRequest req, HttpServletResponse resp, String view)
            throws ServletException, IOException {
        req.setAttribute("csrfToken", BankWeb.csrfToken(req));
        BankRequest.loadMessage(req);
        forward(req, resp, view);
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
