package bank.maintenance.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.maintenance.dto.MaintenanceDTO;
import bank.maintenance.dto.MaintenanceStatus;

// 현호작성
public class MaintenanceDAO {

	// 점검 일정 등록
	public int insert(Connection conn, MaintenanceDTO dto) throws SQLException {
		String sql = "INSERT INTO BANK_MAINTENANCE (START_TIME, END_TIME, DESCRIPTION) VALUES (?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(dto.getStartTime()));
			ps.setTimestamp(2, Timestamp.valueOf(dto.getEndTime()));
			ps.setString(3, dto.getDescription());
			return ps.executeUpdate();
		}
	}

	// 점검 일정 전체 (최신순)
	public List<MaintenanceDTO> findAll(Connection conn) throws SQLException {
		String sql = "SELECT * FROM BANK_MAINTENANCE ORDER BY MAINTENANCE_ID DESC";

		List<MaintenanceDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				list.add(maintenanceDtoMapper(rs));
			}
		}
		return list;
	}

	// 시작 시각이 된 예정 점검 -> RUNNING
	public int startDue(Connection conn, LocalDateTime now) throws SQLException {
		String sql = "UPDATE BANK_MAINTENANCE SET STATUS = 'RUNNING' "
				+ "WHERE STATUS = 'SCHEDULED' AND START_TIME <= ? AND END_TIME > ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(now));
			ps.setTimestamp(2, Timestamp.valueOf(now));
			return ps.executeUpdate();
		}
	}

	// 끝 시각이 지난 점검 -> COMPLETED
	public int completeDue(Connection conn, LocalDateTime now) throws SQLException {
		String sql = "UPDATE BANK_MAINTENANCE SET STATUS = 'COMPLETED' "
				+ "WHERE STATUS IN ('SCHEDULED', 'RUNNING') AND END_TIME <= ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(now));
			return ps.executeUpdate();
		}
	}

	// 지금 진행 중인 점검 (여러 개면 가장 늦게 끝나는 것, 없으면 null)
	public MaintenanceDTO findRunning(Connection conn) throws SQLException {
		String sql = "SELECT * FROM BANK_MAINTENANCE WHERE STATUS = 'RUNNING' "
				+ "ORDER BY END_TIME DESC FETCH FIRST 1 ROWS ONLY";

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			return rs.next() ? maintenanceDtoMapper(rs) : null;
		}
	}

	// until 전에 시작하는 가장 가까운 예정 점검 (없으면 null)
	public MaintenanceDTO findUpcoming(Connection conn, LocalDateTime until) throws SQLException {
		String sql = "SELECT * FROM BANK_MAINTENANCE WHERE STATUS = 'SCHEDULED' AND START_TIME <= ? "
				+ "ORDER BY START_TIME FETCH FIRST 1 ROWS ONLY";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(until));
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? maintenanceDtoMapper(rs) : null;
			}
		}
	}

	// 지금 바로 점검 종료 (아직 시작 전이면 시작 1초 뒤로 끝 시각을 맞춤 -> 끝 > 시작 제약)
	public int endNow(Connection conn, long maintenanceId, LocalDateTime now) throws SQLException {
		String sql = "UPDATE BANK_MAINTENANCE SET STATUS = 'COMPLETED', "
				+ "END_TIME = CASE WHEN START_TIME < ? THEN ? ELSE START_TIME + INTERVAL '1' SECOND END "
				+ "WHERE MAINTENANCE_ID = ? AND STATUS IN ('SCHEDULED', 'RUNNING')";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(now));
			ps.setTimestamp(2, Timestamp.valueOf(now));
			ps.setLong(3, maintenanceId);
			return ps.executeUpdate();
		}
	}

	// 예정 점검 삭제 (시작 전일 때만)
	public int deleteScheduled(Connection conn, long maintenanceId) throws SQLException {
		String sql = "DELETE FROM BANK_MAINTENANCE WHERE MAINTENANCE_ID = ? AND STATUS = 'SCHEDULED'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, maintenanceId);
			return ps.executeUpdate();
		}
	}

	// MaintenanceDTO로 변환
	private MaintenanceDTO maintenanceDtoMapper(ResultSet rs) throws SQLException {

		MaintenanceDTO dto = new MaintenanceDTO();

		dto.setMaintenanceId(rs.getLong("MAINTENANCE_ID"));

		// TimeStamp -> LocalDateTime으로 변환
		dto.setStartTime(rs.getObject("START_TIME", LocalDateTime.class));
		dto.setEndTime(rs.getObject("END_TIME", LocalDateTime.class));

		// 문자열 -> ENUM값으로 변환
		dto.setStatus(MaintenanceStatus.valueOf(rs.getString("STATUS")));

		dto.setDescription(rs.getString("DESCRIPTION"));

		return dto;
	}
}
