package bank.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import bank.common.exception.BankException;

// 금액 계산 및 범위 검사.
public final class MoneyUtil {
    private MoneyUtil() { }

    public static BigDecimal positive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2
                || amount.precision() - amount.scale() > 13) {
            throw new BankException("금액은 0보다 크고 소수 2자리, 정수 13자리 이하여야 합니다.");
        }
        return amount;
    }

    public static BigDecimal add(BigDecimal left, BigDecimal right) {
        return left.add(right).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal subtract(BigDecimal left, BigDecimal right) {
        if (left.compareTo(right) < 0) throw new BankException("잔액이 부족합니다.");
        return left.subtract(right).setScale(2, RoundingMode.HALF_UP);
    }

    // 단리 이자 계산.
    public static BigDecimal simpleInterest(BigDecimal principal, BigDecimal yearlyPercent, long days) {
        if (days < 0) throw new BankException("이자 계산 기간이 올바르지 않습니다.");
        return principal.multiply(yearlyPercent).multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(36500), 2, RoundingMode.HALF_UP);
    }
}
