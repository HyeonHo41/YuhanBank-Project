package bank.schedule.job;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;

import bank.common.scheduler.BankScheduler;
import bank.maintenance.service.MaintenanceState;
import bank.schedule.dto.ReservedTransferDTO;
import bank.schedule.service.ScheduleService;

// 현호작성
// 예약이체 -> 정한 시각에 1회 실행 (schedule)
public final class ReservedTransferJob {

	private static final Logger LOG = Logger.getLogger(ReservedTransferJob.class.getName());
	private static final int RETRY_SECONDS = 30;   // 점검 중이면 이만큼 뒤에 다시 시도

	private ReservedTransferJob() {
	}

	// 예약 1건을 그 시각에 실행되게 등록 (지난 시각이면 바로 실행)
	public static void schedule(long reserveId, LocalDateTime when) {
		long delay = Duration.between(LocalDateTime.now(), when).getSeconds();
		BankScheduler.once("예약이체-" + reserveId, delay, () -> execute(reserveId));
	}

	// 예약 실행 (점검 중이면 30초 뒤 다시 시도)
	private static void execute(long reserveId) {
		if (MaintenanceState.isActive()) {
			BankScheduler.once("예약이체 재시도-" + reserveId, RETRY_SECONDS, () -> execute(reserveId));
			return;
		}
		new ScheduleService().executeReserve(reserveId);
	}

	// 서버 시작 시 대기 중인 예약 다시 등록 (서버가 꺼지면 스케줄러에 걸린 작업이 사라짐)
	public static void restore() {
		List<ReservedTransferDTO> waiting = new ScheduleService().getWaitingReserves();
		for (ReservedTransferDTO r : waiting) {
			schedule(r.getReserveId(), r.getReserveDate());
		}
		LOG.info("예약이체 " + waiting.size() + "건 다시 등록");
	}
}