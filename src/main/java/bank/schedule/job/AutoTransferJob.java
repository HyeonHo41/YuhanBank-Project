package bank.schedule.job;

import bank.common.scheduler.BankScheduler;
import bank.common.scheduler.TimeConfig;
import bank.maintenance.service.MaintenanceState;
import bank.schedule.service.ScheduleService;

// 현호작성
// 자동이체 -> 몇 초마다 실행할 차례가 된 자동이체를 찾아 실행 (scheduleAtFixedRate)
public final class AutoTransferJob {

	private AutoTransferJob() {
	}

	// 서버 시작 시 1번
	public static void start() {
		ScheduleService scheduleService = new ScheduleService();
		BankScheduler.every("자동이체", TimeConfig.JOB_TICK_SECONDS, TimeConfig.JOB_TICK_SECONDS, () -> {
			// 점검 중에는 쉬었다가 점검이 끝나면 밀린 회차 처리
			if (!MaintenanceState.isActive()) {
				scheduleService.runDueAutos();
			}
		});
	}
}