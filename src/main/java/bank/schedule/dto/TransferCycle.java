package bank.schedule.dto;

import java.time.LocalDateTime;

import bank.common.scheduler.TimeConfig;

// 현호작성
public enum TransferCycle {

	// 시연용 주기 (TimeConfig 가속 달력)
	DAILY("매일", TimeConfig.DAY_SECONDS),
	WEEKLY("매주", TimeConfig.WEEK_SECONDS),
	MONTHLY("매월", TimeConfig.MONTH_SECONDS);

	private final String label;
	private final int seconds;

	private TransferCycle(String label, int seconds) {
		this.label = label;
		this.seconds = seconds;
	}

	public String getLabel() {
		return label;
	}

	public int getSeconds() {
		return seconds;
	}

	// 다음 실행 시각
	public LocalDateTime next(LocalDateTime from) {
		return from.plusSeconds(seconds);
	}
}