package bank.account.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

import bank.common.exception.BankException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

// 웹 요청의 입력값 변환 및 결과 메시지 처리.
public final class BankRequest {
    private BankRequest() { }

    public static String value(HttpServletRequest req, String key) {
        String value = req.getParameter(key);
        if (value == null || value.isBlank()) throw new BankException(key + "을(를) 입력하세요.");
        return value.trim();
    }

    public static long id(HttpServletRequest req, String key) {
        try {
            long id = Long.parseLong(value(req, key));
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException e) {
            throw new BankException(key + "은(는) 양의 정수여야 합니다.");
        }
    }

    public static BigDecimal decimal(HttpServletRequest req, String key) {
        try {
            return new BigDecimal(value(req, key));
        } catch (NumberFormatException e) {
            throw new BankException(key + "의 금액 형식이 잘못되었습니다.");
        }
    }

    public static LocalDateTime dateTime(HttpServletRequest req, String key) {
        try {
            return LocalDateTime.parse(value(req, key));
        } catch (DateTimeParseException e) {
            throw new BankException(key + "은(는) YYYY-MM-DDTHH:mm 형식이어야 합니다.");
        }
    }

    public static LocalDate optionalDate(HttpServletRequest req, String key) {
        String value = req.getParameter(key);
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new BankException(key + "은(는) YYYY-MM-DD 형식이어야 합니다.");
        }
    }

    public static void message(HttpServletRequest req, String message) {
        req.getSession().setAttribute("bank.message", message);
    }

    public static void loadMessage(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) return;
        req.setAttribute("message", session.getAttribute("bank.message"));
        req.setAttribute("error", session.getAttribute("bank.error"));
        session.removeAttribute("bank.message");
        session.removeAttribute("bank.error");
    }
}
