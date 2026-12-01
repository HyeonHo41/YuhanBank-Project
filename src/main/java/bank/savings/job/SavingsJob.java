package bank.savings.job;

import bank.common.scheduler.BankScheduler;
import bank.common.scheduler.TimeConfig;
import bank.maintenance.service.MaintenanceState;
import bank.savings.service.SavingsService;

// 현호작성
// 적금 자동 납입·만기 + 예금 이자 배치 -> 몇 초마다 차례가 된 상품을 찾아 처리 (scheduleAtFixedRate)
public final class SavingsJob {

	private SavingsJob() {
	}

	// 서버 시작 시 1번
	public static void start() {
		SavingsService savingsService = new SavingsService();
		// 점검 중에는 쉬었다가 점검이 끝나면 밀린 처리
		BankScheduler.every("적금 자동 납입·만기", TimeConfig.JOB_TICK_SECONDS, TimeConfig.JOB_TICK_SECONDS, () -> {
			if (!MaintenanceState.isActive()) {
				savingsService.runDueSavings();
			}
		});
		BankScheduler.every("예금 이자 배치", TimeConfig.JOB_TICK_SECONDS, TimeConfig.JOB_TICK_SECONDS, () -> {
			if (!MaintenanceState.isActive()) {
				savingsService.runDepositBatch();
			}
		});
	}
}