package bank.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;

import bank.common.exception.BankException;

// 현호작성
public class MoneyUtil {

	// 1일 이체 한도 (이체·증여 합계)
	public static final BigDecimal DAILY_TRANSFER_LIMIT = new BigDecimal("5000000");


	private static final BigDecimal MAX_WON = new BigDecimal("100000000000");

	private MoneyUtil() {
	}

	public static BigDecimal parseWon(String text) {
		if (text == null || text.isBlank()) {
			throw new BankException("금액을 입력해주세요.");
		}


		String clean = text.replace(",", "").trim();
		if (!clean.matches("-?\\d+(\\.\\d+)?")) {
			throw new BankException("금액은 숫자로 입력해주세요.");
		}
		BigDecimal value = new BigDecimal(clean);

		
		if (value.stripTrailingZeros().scale() > 0) {
			throw new BankException("금액은 원 단위 정수로 입력해주세요.");
		}
		if (value.signum() <= 0) {
			throw new BankException("금액은 1원 이상이어야 합니다.");
		}
		if (value.compareTo(MAX_WON) > 0) {
			throw new BankException("금액이 너무 큽니다.");
		}
		return value.setScale(0, RoundingMode.DOWN);
	}

	// 원 미만 버림
	public static BigDecimal trunc(BigDecimal value) {
		return value.setScale(0, RoundingMode.DOWN);
	}

	public static BigDecimal percent(BigDecimal amount, BigDecimal rate) {
		return trunc(amount.multiply(rate).divide(BigDecimal.valueOf(100), 4, RoundingMode.DOWN));
	}

	// 단위 있는 버전 "원"
	public static String won(BigDecimal value) {
		if (value == null) return "-";
		return num(value) + "원";
	}

	// 단위없는 버전
	public static String num(BigDecimal value) {
		if (value == null) return "-";
		return new DecimalFormat("#,##0").format(trunc(value));
	}
}