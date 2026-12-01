package bank.security.service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import bank.common.exception.BankException;
import bank.common.scheduler.BankScheduler;
import bank.common.scheduler.TimeConfig;
import bank.common.util.MoneyUtil;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;
import bank.security.dto.OtpPurpose;

// 현호작성
// 인증번호(OTP) 발급·확인 -> 카운트다운 데몬 스레드가 1초마다 남은 시간을 줄이고 0이 되면 지움
public final class OtpManager {

	public static final BigDecimal LARGE_AMOUNT = new BigDecimal("1000000");   // 이 금액 이상이면 OTP 필요

	// 발급된 OTP 하나 (remaining은 카운트다운 스레드가 바꿔서 volatile)
	private static final class Otp {
		private final String code;
		private final OtpPurpose purpose;
		private volatile int remaining;

		private Otp(String code, OtpPurpose purpose, int remaining) {
			this.code = code;
			this.purpose = purpose;
			this.remaining = remaining;
		}
	}

	// 회원 아이디 -> 현재 OTP (회원당 1개, 여러 스레드가 같이 써서 ConcurrentHashMap)
	private static final Map<String, Otp> OTPS = new ConcurrentHashMap<>();
	private static final SecureRandom RANDOM = new SecureRandom();

	private OtpManager() {
	}

	// 카운트다운 스레드 시작 (서버 시작 시 1번, 종료 시 interrupt로 멈춤)
	public static void start() {
		BankScheduler.daemon("OTP 카운트다운", () -> {
			while (!Thread.currentThread().isInterrupted()) {
				try {
					Thread.sleep(1000);
				} catch (InterruptedException e) {
					// sleep 중 interrupt -> 표시가 지워지므로 다시 세우고 반복 종료
					Thread.currentThread().interrupt();
					break;
				}
				for (Map.Entry<String, Otp> entry : OTPS.entrySet()) {
					Otp otp = entry.getValue();
					otp.remaining--;
					if (otp.remaining <= 0) {
						OTPS.remove(entry.getKey(), otp);
					}
				}
			}
		});
	}

	// 새 인증번호 발급 (이전 번호는 버려짐) -> 6자리 번호 반환
	public static String issue(String memberId, OtpPurpose purpose) {
		String code = String.format("%06d", RANDOM.nextInt(1_000_000));
		OTPS.put(memberId, new Otp(code, purpose, TimeConfig.OTP_SECONDS));
		Notifier.send(memberId, NotiType.OTP, "[" + purpose.getLabel() + "] 인증번호 " + code
				+ " (" + TimeConfig.OTP_SECONDS + "초 안에 입력)", null);
		return code;
	}

	// 남은 초 (없으면 0)
	public static int remaining(String memberId) {
		Otp otp = OTPS.get(memberId);
		return (otp == null) ? 0 : Math.max(0, otp.remaining);
	}

	// 인증번호 확인 -> 맞으면 바로 삭제 (한 번만 사용)
	public static void verify(String memberId, OtpPurpose purpose, String code) {
		Otp otp = OTPS.get(memberId);
		if (otp == null) {
			throw new BankException("인증번호가 없거나 " + TimeConfig.OTP_SECONDS + "초가 지나 만료되었습니다. 다시 받아주세요.");
		}
		if (otp.purpose != purpose) {
			throw new BankException("다른 업무용 인증번호입니다. 다시 받아주세요.");
		}
		if (code == null || !otp.code.equals(code.trim())) {
			throw new BankException("인증번호가 일치하지 않습니다.");
		}
		// 동시에 같은 번호로 두 번 요청 -> 먼저 지운 쪽만 통과
		if (!OTPS.remove(memberId, otp)) {
			throw new BankException("인증번호가 만료되었습니다. 다시 받아주세요.");
		}
	}

	// 금액이 100만원 이상일 때만 OTP 확인
	public static void verifyIfLarge(String memberId, OtpPurpose purpose, BigDecimal amount, String code) {
		if (amount.compareTo(LARGE_AMOUNT) >= 0) {
			verify(memberId, purpose, code);
		}
	}

	// 안내 문구용 기준 금액 (1,000,000원)
	public static String largeAmountText() {
		return MoneyUtil.won(LARGE_AMOUNT);
	}
}
