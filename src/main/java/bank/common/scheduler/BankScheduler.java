package bank.common.scheduler;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

import bank.common.exception.BankException;

// 현호작성
// 모든 스레드를 한 곳에서 관리 (서버 시작 시 start, 종료 시 shutdown -> AppLifecycleListener)
public final class BankScheduler {

	private static final Logger LOG = Logger.getLogger(BankScheduler.class.getName());
	private static final int POOL_SIZE = 4;   // 예약 작업을 돌릴 스레드 수

	private static volatile ScheduledExecutorService pool;
	private static final List<Thread> threads = new CopyOnWriteArrayList<>();

	private BankScheduler() {
	}

	// 스케줄러 시작 (서버 시작 시 1번)
	public static synchronized void start() {
		if (pool != null) return;

		AtomicInteger count = new AtomicInteger();
		pool = Executors.newScheduledThreadPool(POOL_SIZE, r -> {
			Thread t = new Thread(r, "bank-scheduler-" + count.incrementAndGet());
			t.setDaemon(true);   // 서버(JVM)가 끝날 때 같이 끝남
			return t;
		});
		LOG.info("BankScheduler 시작 (스레드 " + POOL_SIZE + "개)");
	}

	// 주기 반복 (scheduleAtFixedRate) -> 자동이체, 감시 스레드
	public static ScheduledFuture<?> every(String name, long initialDelaySec, long periodSec, Runnable job) {
		ScheduledExecutorService p = pool;
		if (p == null) {
			LOG.warning("[" + name + "] 스케줄러가 시작되지 않아 등록하지 못했습니다.");
			return null;
		}
		return p.scheduleAtFixedRate(safe(name, job), initialDelaySec, periodSec, TimeUnit.SECONDS);
	}

	// delaySec 초 뒤 1회 실행 (schedule) -> 예약이체, 청약 발표
	public static ScheduledFuture<?> once(String name, long delaySec, Runnable job) {
		ScheduledExecutorService p = pool;
		if (p == null) {
			LOG.warning("[" + name + "] 스케줄러가 시작되지 않아 등록하지 못했습니다.");
			return null;
		}
		return p.schedule(safe(name, job), Math.max(0, delaySec), TimeUnit.SECONDS);
	}

	// 서버가 꺼질 때까지 도는 데몬 스레드 -> 환율·금은 시세 변동
	// 반복문은 Thread.currentThread().isInterrupted() 로 멈춰야 함
	public static Thread daemon(String name, Runnable loop) {
		Thread t = new Thread(safe(name, loop), name);
		t.setDaemon(true);
		threads.add(t);
		t.start();
		return t;
	}

	// 1회용 작업 스레드 (끝나면 목록에서 빠짐) -> 대출 심사, 환전 처리 지연
	public static Thread worker(String name, Runnable work) {
		Thread t = new Thread(() -> {
			try {
				safe(name, work).run();
			} finally {
				threads.remove(Thread.currentThread());
			}
		}, name);
		t.setDaemon(true);
		threads.add(t);
		t.start();
		return t;
	}

	// 스케줄러 종료 (서버 종료 시) -> 예약된 작업 취소 + 모든 스레드에 interrupt
	public static synchronized void shutdown() {
		if (pool != null) {
			pool.shutdownNow();
			try {
				pool.awaitTermination(3, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			pool = null;
		}
		for (Thread t : threads) {
			t.interrupt();
		}
		threads.clear();
		LOG.info("BankScheduler 종료 - 모든 스레드 정리 완료");
	}

	// 예외가 나도 스케줄러가 멈추지 않게 감싸기
	// (주기 작업에서 예외가 밖으로 나가면 그 작업은 다음부터 조용히 안 돌아감)
	private static Runnable safe(String name, Runnable job) {
		return () -> {
			try {
				job.run();
			} catch (BankException e) {
				LOG.info("[" + name + "] " + e.getMessage());
			} catch (Throwable e) {
				LOG.log(Level.WARNING, "[" + name + "] 작업 중 오류", e);
			}
		};
	}
}