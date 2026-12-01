package bank.common.scheduler;

import java.time.LocalDateTime;

// 현호작성
// 시연용 시간 (발표 때 하루·한 달을 기다릴 수 없어서 초 단위로 줄임) -> 값을 바꾸면 전체 속도가 바뀜
public final class TimeConfig {

	// 가속된 달력
	public static final int DAY_SECONDS = 10;     // 1일
	public static final int WEEK_SECONDS = 30;    // 1주
	public static final int MONTH_SECONDS = 60;   // 1개월

	// 스케줄러 확인 주기
	public static final int JOB_TICK_SECONDS = 5;     // 자동 작업 (실행할 차례가 됐는지)
	public static final int PRICE_TICK_SECONDS = 5;   // 환율·금은 시세 변동

	// 보안
	public static final int OTP_SECONDS = 30;   // OTP 유효 시간
	public static final int AUTO_LOGOUT_SECONDS = 600;       // 10분 동안 아무것도 안 하면 자동 로그아웃
	public static final int AUTO_LOGOUT_WARNING = 60;        // 남은 시간이 60초면 화면에 경고
	public static final int AUTO_LOGOUT_SCAN_SECONDS = 15;   // 감시 스레드 확인 주기
	public static final int SUSPICIOUS_WINDOW_SECONDS = 600; // 이상 거래 감시 구간 (최근 600초)
	public static final int SUSPICIOUS_SCAN_SECONDS = 10;    // 이상 거래 감시 주기

	private TimeConfig() {
	}
	
	// 가속된 달력으로 n개월 뒤 (적금·예금·대출 만기 계산)
	public static LocalDateTime plusMonths(LocalDateTime from, long months) {
		return from.plusSeconds(months * MONTH_SECONDS);
	}
}