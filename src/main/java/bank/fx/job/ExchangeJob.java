package bank.fx.job;

import java.util.List;
import java.util.logging.Logger;

import bank.common.scheduler.BankScheduler;
import bank.fx.service.FxService;
import bank.maintenance.service.MaintenanceState;

// 성현작성
// 환전 처리 지연 -> 신청 후 몇 초 기다렸다가 실제 금액 이동 (Thread + sleep)
public final class ExchangeJob {

	private static final Logger LOG = Logger.getLogger(ExchangeJob.class.getName());

	public static final int PROCESS_DELAY_SECONDS = 5;   // 처리 지연 시간 (시연용, 화면에 "처리 중"이 보이는 시간)
	private static final int RETRY_SECONDS = 30;   // 점검 중이면 이만큼 뒤에 다시 시도
	
	private ExchangeJob() {
	}

	// 환전 1건 처리 스레드 시작 (신청 commit 직후)
	public static void start(long exchangeHistoryId) {
		BankScheduler.worker("환전-" + exchangeHistoryId, () -> {
			try {
				Thread.sleep(PROCESS_DELAY_SECONDS * 1000L);
			} catch (InterruptedException e) {
				// 기다리는 중에 서버 종료 -> 처리하지 않고 끝냄 (PROCESSING 으로 남음 -> 다음 서버 시작 때 restore)
				Thread.currentThread().interrupt();
				return;
			}
			execute(exchangeHistoryId);                            // 변경 후
		});
	}
	
	// 환전 처리 (점검 중이면 30초 뒤 다시 시도)
	private static void execute(long exchangeHistoryId) {
		if (MaintenanceState.isActive()) {
			BankScheduler.once("환전 재시도-" + exchangeHistoryId, RETRY_SECONDS, () -> execute(exchangeHistoryId));
			return;
		}
		new FxService().processExchange(exchangeHistoryId);
	}
	
	// 서버 시작 시 처리 중으로 멈춘 환전 다시 처리 (서버가 꺼지면 대기 중이던 스레드가 사라짐)
	public static void restore() {
		List<Long> processing = new FxService().getProcessingIds();
		for (long exchangeHistoryId : processing) {
			start(exchangeHistoryId);
		}
		LOG.info("처리 중인 환전 " + processing.size() + "건 다시 시작");
	}
}