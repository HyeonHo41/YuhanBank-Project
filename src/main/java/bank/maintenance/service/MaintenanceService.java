package bank.maintenance.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.maintenance.dao.MaintenanceDAO;
import bank.maintenance.dto.MaintenanceDTO;

// 현호작성
public class MaintenanceService {

	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
	private static final int NOTICE_MINUTES = 30;   // 시작 30분 전부터 화면에 예고

	private final MaintenanceDAO maintenanceDAO = new MaintenanceDAO();

	// 점검 일정 등록 (관리자)
	public void add(LocalDateTime start, LocalDateTime end, String description) {
		if (start == null || end == null) {
			throw new BankException("시작·끝 시각을 입력해주세요.");
		}
		if (!end.isAfter(start)) {
			throw new BankException("끝 시각은 시작 시각보다 뒤여야 합니다.");
		}
		if (end.isBefore(LocalDateTime.now())) {
			throw new BankException("이미 지난 시간입니다.");
		}
		if (description != null && description.length() > 60) {
			throw new BankException("점검 내용은 60자 이내로 입력해주세요.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			MaintenanceDTO dto = new MaintenanceDTO();
			dto.setStartTime(start);
			dto.setEndTime(end);
			dto.setDescription(description);
			maintenanceDAO.insert(conn, dto);
		} catch (SQLException e) {
			throw new BankException("점검 일정 등록 중 오류가 발생했습니다.", e);
		}
		refresh();   // 바로 시작하는 점검이면 지금 반영
	}

	// 지금 바로 점검 종료 (관리자)
	public void endNow(long maintenanceId) {
		try (Connection conn = DBUtil.getConnection()) {
			if (maintenanceDAO.endNow(conn, maintenanceId, LocalDateTime.now()) == 0) {
				throw new BankException("이미 끝났거나 없는 점검입니다.");
			}
		} catch (SQLException e) {
			throw new BankException("점검 종료 중 오류가 발생했습니다.", e);
		}
		refresh();
	}

	// 예정 점검 삭제 (관리자)
	public void delete(long maintenanceId) {
		try (Connection conn = DBUtil.getConnection()) {
			if (maintenanceDAO.deleteScheduled(conn, maintenanceId) == 0) {
				throw new BankException("예정 상태의 점검만 삭제할 수 있습니다.");
			}
		} catch (SQLException e) {
			throw new BankException("점검 삭제 중 오류가 발생했습니다.", e);
		}
		refresh();
	}

	// 점검 일정 목록 (관리자)
	public List<MaintenanceDTO> getList() {
		try (Connection conn = DBUtil.getConnection()) {
			return maintenanceDAO.findAll(conn);
		} catch (SQLException e) {
			throw new BankException("점검 일정 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 시각에 맞춰 상태 바꾸고 상태 플래그·안내 문구 갱신 (스케줄러가 5초마다 호출)
	public void refresh() {
		LocalDateTime now = LocalDateTime.now();
		MaintenanceDTO running;
		MaintenanceDTO upcoming;

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				maintenanceDAO.startDue(conn, now);
				maintenanceDAO.completeDue(conn, now);
				running = maintenanceDAO.findRunning(conn);
				upcoming = maintenanceDAO.findUpcoming(conn, now.plusMinutes(NOTICE_MINUTES));
				conn.commit();

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("점검 상태 확인 중 오류가 발생했습니다.", e);
		}

		if (running != null) {
			MaintenanceState.update(true, "지금은 은행 점검 중입니다 (~" + running.getEndTime().format(TIME_FORMAT)
					+ "). 입금·출금·이체 등 거래가 잠시 중단됩니다. " + nvl(running.getDescription()));
		} else if (upcoming != null) {
			MaintenanceState.update(false, "점검 예정: " + upcoming.getStartTime().format(TIME_FORMAT) + " ~ "
					+ upcoming.getEndTime().format(TIME_FORMAT) + " " + nvl(upcoming.getDescription()));
		} else {
			MaintenanceState.update(false, null);
		}
	}

	private String nvl(String value) {
		return (value == null) ? "" : value;
	}
}
