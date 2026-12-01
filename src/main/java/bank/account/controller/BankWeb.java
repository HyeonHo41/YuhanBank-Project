package bank.account.controller;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import bank.account.dao.Db;
import bank.account.dao.Sql;
import bank.common.exception.BankException;
import bank.member.dto.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

// 로그인 및 관리자 확인, CSRF 토큰 처리.
public final class BankWeb {
    private static final String CSRF = "bankB.csrf";
    private BankWeb() { }

    public static String memberId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null || !(session.getAttribute("loginUser") instanceof LoginUser user))
            throw new BankException("로그인이 필요합니다.");
        String id = user.getMemberId();
        boolean active = Db.read(conn -> {
            try (var ps = Sql.bind(conn, "SELECT MEMBER_STATUS FROM MEMBER WHERE MEMBER_ID=?", id);
                 var rs = ps.executeQuery()) {
                return rs.next() && "ACTIVE".equals(rs.getString(1));
            }
        });
        if (!active) throw new BankException("정상 회원만 이용할 수 있습니다.");
        return id;
    }

    public static void requireAdmin(String memberId) {
        boolean admin = Db.read(conn -> {
            try (var ps = Sql.bind(conn,
                    "SELECT MEMBER_ROLE FROM MEMBER WHERE MEMBER_ID=? AND MEMBER_STATUS='ACTIVE'", memberId);
                 var rs = ps.executeQuery()) {
                return rs.next() && "ADMIN".equals(rs.getString(1));
            }
        });
        if (!admin) throw new BankException("관리자만 접근할 수 있습니다.");
    }

    // 조회 시 발급한 토큰을 변경 요청에 함께 전달.
    public static String csrfToken(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) throw new BankException("로그인이 필요합니다.");
        String token = (String) session.getAttribute(CSRF);
        if (token == null) {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
            session.setAttribute(CSRF, token);
        }
        return token;
    }

    public static void requireCsrf(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) throw new BankException("로그인이 필요합니다.");
        String token = (String) session.getAttribute(CSRF);
        String input = req.getHeader("X-CSRF-Token");
        if (input == null) input = req.getParameter("csrfToken");
        if (token == null || input == null || !MessageDigest.isEqual(
                token.getBytes(StandardCharsets.UTF_8), input.getBytes(StandardCharsets.UTF_8)))
            throw new SecurityException("CSRF 토큰이 올바르지 않습니다.");
    }

}
