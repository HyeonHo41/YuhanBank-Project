package bank.loan.job;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

import bank.common.scheduler.BankScheduler;
import bank.loan.service.LoanService;
import bank.maintenance.service.MaintenanceState;

// 성현작성
// 대출 심사 -> 단계마다 sleep 하며 진행률을 올리고, 끝나면 승인·거절 (Thread + sleep + volatile 진행률)
public final class LoanReviewJob {

	private static final Logger LOG = Logger.getLogger(LoanReviewJob.class.getName());

	private static final String[] STEPS = { "신청 접수", "신용 조회", "소득 확인", "한도 산정", "최종 결정" };
	public static final int STEP_SECONDS = 2;          // 단계마다 걸리는 시간 (시연용)
	private static final int MAINTENANCE_WAIT_SECONDS = 5;   // 점검 중이면 이만큼씩 기다렸다가 다시 확인

	// 심사 중인 대출의 진행 상황 (대출 번호 -> 진행 상황, 화면이 fetch 로 읽어 감)
	private static final Map<Long, Progress> PROGRESS = new ConcurrentHashMap<>();

	// 진행 상황 1건 (심사 스레드가 쓰고 요청 스레드가 읽음 -> volatile 로 바로 보이게)
	private static final class Progress {
		volatile int percent;     // 0 ~ 100
		volatile String step;     // 지금 단계 이름
	}

	private LoanReviewJob() {
	}

	// 대출 1건 심사 스레드 시작 (신청 commit 직후)
	public static void start(long loanId) {
		Progress p = new Progress();
		p.step = STEPS[0];
		PROGRESS.put(loanId, p);

		BankScheduler.worker("대출심사-" + loanId, () -> {
			try {
				// 단계마다 sleep -> 끝나면 진행률 올림 (5단계 × 20%)
				for (int i = 0; i < STEPS.length; i++) {
					p.step = STEPS[i];
					Thread.sleep(STEP_SECONDS * 1000L);
					p.percent = (i + 1) * 100 / STEPS.length;
				}

				// 승인되면 대출금이 입금됨 -> 점검 중이면 끝날 때까지 기다림
				while (MaintenanceState.isActive()) {
					p.step = "점검 대기";
					Thread.sleep(MAINTENANCE_WAIT_SECONDS * 1000L);
				}

				new LoanService().review(loanId);

			} catch (InterruptedException e) {
				// 심사 중에 서버 종료 -> 결과를 내지 않고 끝냄 (WAIT 로 남음 -> 다음 서버 시작 때 restore)
				Thread.currentThread().interrupt();
			} finally {
				PROGRESS.remove(loanId);
			}
		});
	}

	// 진행률 % (심사가 끝났거나 없는 대출이면 0)
	public static int getProgress(long loanId) {
		Progress p = PROGRESS.get(loanId);
		return (p == null) ? 0 : p.percent;
	}

	// 지금 단계 이름 (없으면 null)
	public static String getStep(long loanId) {
		Progress p = PROGRESS.get(loanId);
		return (p == null) ? null : p.step;
	}

	// 서버 시작 시 심사 중으로 멈춘 대출 다시 심사 (처음 단계부터)
	public static void restore() {
		List<Long> waiting = new LoanService().getWaitingIds();
		for (long loanId : waiting) {
			start(loanId);
		}
		LOG.info("심사 중인 대출 " + waiting.size() + "건 다시 시작");
	}
}