package bank.sub.job;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;

import bank.common.scheduler.BankScheduler;
import bank.sub.dto.SubDrawDTO;
import bank.sub.service.SubService;

// 성현작성
// 청약 당첨 발표 -> 회차의 발표 시각에 1회 추첨 (schedule)
public final class SubDrawJob {

	private static final Logger LOG = Logger.getLogger(SubDrawJob.class.getName());

	private SubDrawJob() {
	}

	// 회차 1개를 발표 시각에 추첨되게 등록 (지난 시각이면 바로 추첨)
	public static void schedule(long drawId, LocalDateTime when) {
		long delay = Duration.between(LocalDateTime.now(), when).getSeconds();
		BankScheduler.once("청약발표-" + drawId, delay, () -> new SubService().draw(drawId));
	}

	// 서버 시작 시 발표 대기 중인 회차 다시 등록 (서버가 꺼지면 스케줄러에 걸린 작업이 사라짐)
	public static void restore() {
		List<SubDrawDTO> waiting = new SubService().getWaitingDraws();
		for (SubDrawDTO d : waiting) {
			schedule(d.getDrawId(), d.getDrawDate());
		}
		LOG.info("청약 발표 대기 " + waiting.size() + "건 다시 등록");
	}
}