package bank.loan.job;

import bank.common.scheduler.BankScheduler;
import bank.common.scheduler.TimeConfig;
import bank.loan.service.LoanService;
import bank.maintenance.service.MaintenanceState;

// 성현작성
// 대출 이자 차감·연체·만기 -> 몇 초마다 이자 차감 차례가 된 대출을 찾아 처리 (scheduleAtFixedRate)
public final class LoanInterestJob {

	private LoanInterestJob() {
	}

	// 서버 시작 시 1번
	public static void start() {
		LoanService loanService = new LoanService();
		BankScheduler.every("대출 이자", TimeConfig.JOB_TICK_SECONDS, TimeConfig.JOB_TICK_SECONDS, () -> {
			// 점검 중에는 쉬었다가 점검이 끝나면 밀린 회차 처리
			if (!MaintenanceState.isActive()) {
				loanService.runDueInterests();
			}
		});
	}
}