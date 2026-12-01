package bank.schedule.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.schedule.dto.ReserveStatus;
import bank.schedule.dto.ReservedTransferDTO;

// 현호작성
public class ReservedTransferDAO {

	// 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NUMBER = "SELECT R.*, FA.ACCOUNT_NUMBER AS FROM_NUMBER, TA.ACCOUNT_NUMBER AS TO_NUMBER "
			+ "FROM RESERVED_TRANSFER R "
			+ "JOIN ACCOUNT FA ON FA.ACCOUNT_ID = R.FROM_ACCOUNT_ID "
			+ "JOIN ACCOUNT TA ON TA.ACCOUNT_ID = R.TO_ACCOUNT_ID ";

	// 예약 등록 -> 새 예약 번호 반환
	public long insert(Connection conn, ReservedTransferDTO dto) throws SQLException {
		String sql = "INSERT INTO RESERVED_TRANSFER (FROM_ACCOUNT_ID, TO_ACCOUNT_ID, AMOUNT, RESERVE_DATE) "
				+ "VALUES (?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {"RESERVE_ID"})) {
			ps.setLong(1, dto.getFromAccountId());
			ps.setLong(2, dto.getToAccountId());
			ps.setBigDecimal(3, dto.getAmount());
			ps.setTimestamp(4, Timestamp.valueOf(dto.getReserveDate()));
			ps.executeUpdate();

			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getLong(1);
			}
		}
	}

	// 예약 조회 행잠금용 (실행 직전)
	public ReservedTransferDTO findByIdForUpdate(Connection conn, long reserveId) throws SQLException {
		// OF R.STATUS -> 예약 행만 잠금 (계좌 행은 MoneyService가 순서대로 잠금)
		String sql = SELECT_WITH_NUMBER + "WHERE R.RESERVE_ID = ? FOR UPDATE OF R.STATUS";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, reserveId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return reservedDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 내 예약 목록 (최신순)
	public List<ReservedTransferDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE FA.MEMBER_ID = ? ORDER BY R.RESERVE_ID DESC";

		List<ReservedTransferDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(reservedDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 대기 중인 예약 전체 (서버 시작 시 스케줄러에 다시 등록)
	public List<ReservedTransferDTO> findWaiting(Connection conn) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE R.STATUS = 'WAITING' ORDER BY R.RESERVE_DATE";

		List<ReservedTransferDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				list.add(reservedDtoMapper(rs));
			}
		}
		return list;
	}

	// 예약 취소 (본인 + 대기 중일 때만)
	public int cancel(Connection conn, long reserveId, String memberId) throws SQLException {
		String sql = "UPDATE RESERVED_TRANSFER SET STATUS = 'CANCELLED' "
				+ "WHERE RESERVE_ID = ? AND STATUS = 'WAITING' "
				+ "AND FROM_ACCOUNT_ID IN (SELECT ACCOUNT_ID FROM ACCOUNT WHERE MEMBER_ID = ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, reserveId);
			ps.setString(2, memberId);
			return ps.executeUpdate();
		}
	}

	// 실행 완료
	public int complete(Connection conn, long reserveId) throws SQLException {
		String sql = "UPDATE RESERVED_TRANSFER SET STATUS = 'COMPLETED', EXECUTED_AT = CURRENT_TIMESTAMP "
				+ "WHERE RESERVE_ID = ? AND STATUS = 'WAITING'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, reserveId);
			return ps.executeUpdate();
		}
	}

	// 실행 실패 + 실패 이유
	public int fail(Connection conn, long reserveId, String reason) throws SQLException {
		String sql = "UPDATE RESERVED_TRANSFER SET STATUS = 'FAILED', EXECUTED_AT = CURRENT_TIMESTAMP, "
				+ "FAILURE_REASON = ? WHERE RESERVE_ID = ? AND STATUS = 'WAITING'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, reason);
			ps.setLong(2, reserveId);
			return ps.executeUpdate();
		}
	}

	// ReservedTransferDTO로 변환
	private ReservedTransferDTO reservedDtoMapper(ResultSet rs) throws SQLException {

		ReservedTransferDTO dto = new ReservedTransferDTO();

		dto.setReserveId(rs.getLong("RESERVE_ID"));
		dto.setFromAccountId(rs.getLong("FROM_ACCOUNT_ID"));
		dto.setToAccountId(rs.getLong("TO_ACCOUNT_ID"));
		dto.setAmount(rs.getBigDecimal("AMOUNT"));

		// TimeStamp -> LocalDateTime으로 변환 (NULL이면 null)
		dto.setReserveDate(rs.getObject("RESERVE_DATE", LocalDateTime.class));
		dto.setCreatedAt(rs.getObject("CREATED_AT", LocalDateTime.class));
		dto.setExecutedAt(rs.getObject("EXECUTED_AT", LocalDateTime.class));

		// 문자열 -> ENUM값으로 변환
		dto.setStatus(ReserveStatus.valueOf(rs.getString("STATUS")));

		dto.setFailureReason(rs.getString("FAILURE_REASON"));

		// JOIN 해서 가져온 화면용 값
		dto.setFromNumber(rs.getString("FROM_NUMBER"));
		dto.setToNumber(rs.getString("TO_NUMBER"));

		return dto;
	}
}