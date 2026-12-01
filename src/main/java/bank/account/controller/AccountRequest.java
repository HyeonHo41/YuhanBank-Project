package bank.account.controller;

import bank.account.service.AccountService;
import bank.common.exception.BankException;
import bank.account.controller.BankRequest;
import jakarta.servlet.http.HttpServletRequest;

// 계좌 요청값 변환 및 본인 계좌 확인.
public final class AccountRequest {
    private static final AccountService accountService = new AccountService();

    private AccountRequest() { }

    // 수취 계좌번호로 계좌 ID 조회.
    public static long recipient(HttpServletRequest req) {
        return accountService.recipientAccountId(BankRequest.value(req, "toNumber"));
    }

    // 본인 명의의 정상 계좌인지 확인.
    public static long ownAccount(HttpServletRequest req, String memberId, String param) {
        long accountId = BankRequest.id(req, param);
        accountService.requireOwnStandardAccount(memberId, accountId);
        return accountId;
    }

    // 계좌 비밀번호 검사.
    public static void pin(HttpServletRequest req, String memberId,
                           long accountId, String param) {
        if (!accountService.checkPin(memberId, accountId, req.getParameter(param))) {
            throw new BankException("계좌 비밀번호가 일치하지 않습니다.");
        }
    }
}
