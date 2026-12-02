package bank.sub.job;

import bank.common.scheduler.BankScheduler;
import bank.common.scheduler.TimeConfig;
import bank.maintenance.service.MaintenanceState;
import bank.sub.service.SubService;

// 성현작성
// 청약 자동 납입 + 이자 -> 몇 초마다 이번 회차를 아직 안 낸 청약을 찾아 납입 (scheduleAtFixedRate)
public final class SubPaymentJob {

	private SubPaymentJob() {
	}

	// 서버 시작 시 1번
	public static void start() {
		SubService subService = new SubService();
		BankScheduler.every("청약 자동 납입", TimeConfig.JOB_TICK_SECONDS, TimeConfig.JOB_TICK_SECONDS, () -> {
			// 점검 중에는 쉬었다가 점검이 끝나면 이번 회차 납입
			if (!MaintenanceState.isActive()) {
				subService.runDuePayments();
			}
		});
	}
}