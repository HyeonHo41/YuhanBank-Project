package bank.maintenance.job;

import bank.common.scheduler.BankScheduler;
import bank.common.scheduler.TimeConfig;
import bank.maintenance.service.MaintenanceService;

// 현호작성
// 은행 점검 -> 몇 초마다 점검 시작·종료 시각을 확인해서 상태 플래그 갱신 (scheduleAtFixedRate)
public final class MaintenanceJob {

	private MaintenanceJob() {
	}

	// 서버 시작 시 1번 (켜자마자 한 번 확인 -> 점검 중에 서버를 켜도 바로 막힘)
	public static void start() {
		MaintenanceService maintenanceService = new MaintenanceService();
		maintenanceService.refresh();
		BankScheduler.every("은행 점검 확인", TimeConfig.JOB_TICK_SECONDS, TimeConfig.JOB_TICK_SECONDS,
				maintenanceService::refresh);
	}
}
