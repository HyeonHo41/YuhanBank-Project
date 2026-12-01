package bank.schedule.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.schedule.dto.AutoStatus;
import bank.schedule.dto.AutoTransferDTO;
import bank.schedule.dto.TransferCycle;

// 현호작성
public class AutoTransferDAO {

	// 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NUMBER = "SELECT T.*, FA.ACCOUNT_NUMBER AS FROM_NUMBER, TA.ACCOUNT_NUMBER AS TO_NUMBER "
			+ "FROM AUTO_TRANSFER T "
			+ "JOIN ACCOUNT FA ON FA.ACCOUNT_ID = T.FROM_ACCOUNT_ID "
			+ "JOIN ACCOUNT TA ON TA.ACCOUNT_ID = T.TO_ACCOUNT_ID ";

	// 자동이체 등록 -> 새 자동이체 번호 반환
	public long insert(Connection conn, AutoTransferDTO dto) throws SQLException {
		String sql = "INSERT INTO AUTO_TRANSFER (FROM_ACCOUNT_ID, TO_ACCOUNT_ID, AMOUNT, TRANSFER_CYCLE, NEXT_RUN_AT, END_DATE) "
				+ "VALUES (?, ?, ?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {"AUTO_TRANSFER_ID"})) {
			ps.setLong(1, dto.getFromAccountId());
			ps.setLong(2, dto.getToAccountId());
			ps.setBigDecimal(3, dto.getAmount());
			ps.setString(4, dto.getTransferCycle().name());
			ps.setTimestamp(5, Timestamp.valueOf(dto.getNextRunAt()));

			// 종료일 없음(무기한)은 NULL
			if (dto.getEndDate() == null) {
				ps.setNull(6, Types.DATE);
			} else {
				ps.setDate(6, Date.valueOf(dto.getEndDate()));
			}
			ps.executeUpdate();

			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getLong(1);
			}
		}
	}

	// 자동이체 조회 행잠금용 (실행 직전)
	public AutoTransferDTO findByIdForUpdate(Connection conn, long autoTransferId) throws SQLException {
		// OF T.STATUS -> 자동이체 행만 잠금 (계좌 행은 MoneyService가 순서대로 잠금)
		String sql = SELECT_WITH_NUMBER + "WHERE T.AUTO_TRANSFER_ID = ? FOR UPDATE OF T.STATUS";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, autoTransferId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return autoDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 내 자동이체 목록 + 실행 횟수 (최신순)
	public List<AutoTransferDTO> findByMember(Connection conn, String memberId) throws SQLException {
		// 실행 횟수 = 거래내역에 남은 'AUTO:번호:' 로 시작하는 키 개수
		String sql = "SELECT T.*, FA.ACCOUNT_NUMBER AS FROM_NUMBER, TA.ACCOUNT_NUMBER AS TO_NUMBER, "
				+ "(SELECT COUNT(*) FROM TRANSACTION_HISTORY H WHERE H.ACCOUNT_ID = T.FROM_ACCOUNT_ID "
				+ " AND H.SOURCE_KEY LIKE 'AUTO:' || T.AUTO_TRANSFER_ID || ':%') AS RUN_COUNT "
				+ "FROM AUTO_TRANSFER T "
				+ "JOIN ACCOUNT FA ON FA.ACCOUNT_ID = T.FROM_ACCOUNT_ID "
				+ "JOIN ACCOUNT TA ON TA.ACCOUNT_ID = T.TO_ACCOUNT_ID "
				+ "WHERE FA.MEMBER_ID = ? ORDER BY T.AUTO_TRANSFER_ID DESC";

		List<AutoTransferDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					AutoTransferDTO dto = autoDtoMapper(rs);
					dto.setRunCount(rs.getInt("RUN_COUNT"));
					list.add(dto);
				}
			}
		}
		return list;
	}

	// 실행할 차례가 된 자동이체 번호들 (스케줄러가 주기적으로 호출)
	public List<Long> findDueIds(Connection conn, LocalDateTime now) throws SQLException {
		String sql = "SELECT AUTO_TRANSFER_ID FROM AUTO_TRANSFER "
				+ "WHERE STATUS = 'ACTIVE' AND NEXT_RUN_AT <= ? ORDER BY NEXT_RUN_AT";

		List<Long> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(now));
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(rs.getLong(1));
				}
			}
		}
		return list;
	}

	// 자동이체 해지 (본인 + 진행 중일 때만)
	public int stop(Connection conn, long autoTransferId, String memberId) throws SQLException {
		String sql = "UPDATE AUTO_TRANSFER SET STATUS = 'STOPPED' "
				+ "WHERE AUTO_TRANSFER_ID = ? AND STATUS = 'ACTIVE' "
				+ "AND FROM_ACCOUNT_ID IN (SELECT ACCOUNT_ID FROM ACCOUNT WHERE MEMBER_ID = ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, autoTransferId);
			ps.setString(2, memberId);
			return ps.executeUpdate();
		}
	}

	// 종료일 지남 -> 자동 해지 (스케줄러)
	public int stopByEndDate(Connection conn, long autoTransferId) throws SQLException {
		String sql = "UPDATE AUTO_TRANSFER SET STATUS = 'STOPPED' WHERE AUTO_TRANSFER_ID = ? AND STATUS = 'ACTIVE'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, autoTransferId);
			return ps.executeUpdate();
		}
	}

	// 이번 회차 실행 완료 -> 다음 실행 시각 + 마지막 실행 시각
	public int markRun(Connection conn, long autoTransferId, LocalDateTime nextRunAt) throws SQLException {
		String sql = "UPDATE AUTO_TRANSFER SET NEXT_RUN_AT = ?, LAST_RUN_AT = CURRENT_TIMESTAMP "
				+ "WHERE AUTO_TRANSFER_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(nextRunAt));
			ps.setLong(2, autoTransferId);
			return ps.executeUpdate();
		}
	}

	// 이번 회차 건너뜀 (잔액 부족 등) -> 다음 실행 시각만
	public int skipRun(Connection conn, long autoTransferId, LocalDateTime nextRunAt) throws SQLException {
		String sql = "UPDATE AUTO_TRANSFER SET NEXT_RUN_AT = ? WHERE AUTO_TRANSFER_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(nextRunAt));
			ps.setLong(2, autoTransferId);
			return ps.executeUpdate();
		}
	}

	// AutoTransferDTO로 변환
	private AutoTransferDTO autoDtoMapper(ResultSet rs) throws SQLException {

		AutoTransferDTO dto = new AutoTransferDTO();

		dto.setAutoTransferId(rs.getLong("AUTO_TRANSFER_ID"));
		dto.setFromAccountId(rs.getLong("FROM_ACCOUNT_ID"));
		dto.setToAccountId(rs.getLong("TO_ACCOUNT_ID"));
		dto.setAmount(rs.getBigDecimal("AMOUNT"));

		// 문자열 -> ENUM값으로 변환
		dto.setTransferCycle(TransferCycle.valueOf(rs.getString("TRANSFER_CYCLE")));
		dto.setStatus(AutoStatus.valueOf(rs.getString("STATUS")));

		// TimeStamp -> LocalDateTime으로 변환 (NULL이면 null)
		dto.setNextRunAt(rs.getObject("NEXT_RUN_AT", LocalDateTime.class));
		dto.setLastRunAt(rs.getObject("LAST_RUN_AT", LocalDateTime.class));
		dto.setCreatedAt(rs.getObject("CREATED_AT", LocalDateTime.class));

		// DATE -> LocalDate로 변환 (NULL이면 null)
		dto.setEndDate(rs.getObject("END_DATE", LocalDate.class));

		// JOIN 해서 가져온 화면용 값
		dto.setFromNumber(rs.getString("FROM_NUMBER"));
		dto.setToNumber(rs.getString("TO_NUMBER"));

		return dto;
	}
}