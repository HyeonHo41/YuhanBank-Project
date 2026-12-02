package bank.metal.job;

import java.util.logging.Level;
import java.util.logging.Logger;

import bank.common.scheduler.BankScheduler;
import bank.common.scheduler.TimeConfig;
import bank.metal.service.MetalService;

// 성현작성
// 실시간 금·은 시세 변동 -> 서버가 꺼질 때까지 몇 초마다 시세를 바꾸는 데몬 스레드
public final class MetalDaemonJob {

	private static final Logger LOG = Logger.getLogger(MetalDaemonJob.class.getName());

	private MetalDaemonJob() {
	}

	// 서버 시작 시 1번
	public static void start() {
		MetalService metalService = new MetalService();

		BankScheduler.daemon("금·은 시세", () -> {
			// 서버 종료 시 BankScheduler.shutdown()이 interrupt -> 반복 종료
			while (!Thread.currentThread().isInterrupted()) {
				try {
					metalService.changePrices();
				} catch (RuntimeException e) {
					// DB 오류가 나도 데몬은 멈추지 않고 다음 회차에 다시 시도
					LOG.log(Level.WARNING, "[금·은 시세] 변동 실패 - 다음 회차에 다시 시도", e);
				}

				try {
					Thread.sleep(TimeConfig.PRICE_TICK_SECONDS * 1000L);
				} catch (InterruptedException e) {
					// sleep 중에 interrupt -> 플래그를 다시 세우고 반복 종료
					Thread.currentThread().interrupt();
				}
			}
		});
	}
}