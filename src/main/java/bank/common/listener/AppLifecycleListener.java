package bank.common.listener;

import java.sql.Driver;
import java.sql.DriverManager;
import java.util.Enumeration;
import java.util.logging.Level;
import java.util.logging.Logger;

import bank.common.scheduler.BankScheduler;
import bank.maintenance.job.MaintenanceJob;
import bank.member.job.LoginLockScheduler;
import bank.savings.job.SavingsJob;
import bank.schedule.job.AutoTransferJob;
import bank.schedule.job.ReservedTransferJob;
import bank.security.service.AutoLogoutWatcher;
import bank.security.service.OtpManager;
import bank.security.service.SuspiciousWatcher;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

// 현호작성
// 서버 시작·종료 시 스레드 관리 (웹에는 main()이 없어서 Tomcat이 대신 호출)
@WebListener
public class AppLifecycleListener implements ServletContextListener {

	private static final Logger LOG = Logger.getLogger(AppLifecycleListener.class.getName());

	// 서버 시작 -> 스케줄러 켜고 각 기능의 스레드 시작
	@Override
	public void contextInitialized(ServletContextEvent sce) {
		BankScheduler.start();

		// 점검 상태를 먼저 확인 (다른 작업들이 이 값을 봄)
		start("은행 점검 확인", MaintenanceJob::start);

		// 예약·자동이체
		start("예약이체 복구", ReservedTransferJob::restore);
		start("자동이체", AutoTransferJob::start);
		start("적금 자동 납입·예금 이자", SavingsJob::start);
		start("OTP 카운트다운", OtpManager::start);
		start("로그인 잠금 해제 복구", LoginLockScheduler::restore);
		start("자동 로그아웃 감시", AutoLogoutWatcher::start);
		start("이상 거래 감시", SuspiciousWatcher::start);

		// 대출·환전·금은·청약 스레드는 여기에 start(...) 한 줄씩 추가

		LOG.info("YuhanBank 시작 완료");
	}

	// 서버 종료 -> 모든 스레드 정리 + JDBC 드라이버 해제
	@Override
	public void contextDestroyed(ServletContextEvent sce) {
		BankScheduler.shutdown();

		// 이 웹앱이 등록한 드라이버만 해제 (Tomcat 메모리 누수 경고 방지)
		ClassLoader cl = Thread.currentThread().getContextClassLoader();
		Enumeration<Driver> drivers = DriverManager.getDrivers();
		while (drivers.hasMoreElements()) {
			Driver d = drivers.nextElement();
			if (d.getClass().getClassLoader() == cl) {
				try {
					DriverManager.deregisterDriver(d);
				} catch (Exception ignore) {
				}
			}
		}
		LOG.info("YuhanBank 종료");
	}

	// 하나가 실패해도 나머지는 계속 시작
	private void start(String name, Runnable starter) {
		try {
			starter.run();
			LOG.info("시작: " + name);
		} catch (Exception e) {
			LOG.log(Level.WARNING, "시작 실패: " + name + " - " + e.getMessage(), e);
		}
	}
}