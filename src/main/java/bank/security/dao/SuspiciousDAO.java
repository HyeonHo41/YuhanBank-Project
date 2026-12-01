package bank.security.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.security.dto.DetectType;
import bank.security.dto.SuspiciousLogDTO;

// 현호작성
public class SuspiciousDAO {

	// 규칙 1 : 구간 안에서 고액 출금·이체·증여가 n번 이상인 계좌
	public List<SuspiciousLogDTO> findRepeatedLarge(Connection conn, LocalDateTime from, BigDecimal amount, int count)
			throws SQLException {
		String sql = "SELECT T.ACCOUNT_ID, A.MEMBER_ID, A.ACCOUNT_NUMBER, COUNT(*) AS CNT, SUM(T.AMOUNT) AS TOTAL "
				+ "FROM TRANSACTION_HISTORY T JOIN ACCOUNT A ON A.ACCOUNT_ID = T.ACCOUNT_ID "
				+ "WHERE T.TRANSACTION_TYPE IN ('WITHDRAW', 'TRANSFER_OUT', 'GIFT_OUT') "
				+ "AND T.AMOUNT >= ? AND T.TRANSACTION_DATE >= ? "
				+ "GROUP BY T.ACCOUNT_ID, A.MEMBER_ID, A.ACCOUNT_NUMBER HAVING COUNT(*) >= ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setBigDecimal(1, amount);
			ps.setTimestamp(2, Timestamp.valueOf(from));
			ps.setInt(3, count);
			return candidates(ps, DetectType.LARGE_WITHDRAW);
		}
	}

	// 규칙 2 : 구간 안에서 고액 증여가 있는 계좌
	public List<SuspiciousLogDTO> findLargeGifts(Connection conn, LocalDateTime from, BigDecimal amount)
			throws SQLException {
		String sql = "SELECT T.ACCOUNT_ID, A.MEMBER_ID, A.ACCOUNT_NUMBER, COUNT(*) AS CNT, SUM(T.AMOUNT) AS TOTAL "
				+ "FROM TRANSACTION_HISTORY T JOIN ACCOUNT A ON A.ACCOUNT_ID = T.ACCOUNT_ID "
				+ "WHERE T.TRANSACTION_TYPE = 'GIFT_OUT' AND T.AMOUNT >= ? AND T.TRANSACTION_DATE >= ? "
				+ "GROUP BY T.ACCOUNT_ID, A.MEMBER_ID, A.ACCOUNT_NUMBER";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setBigDecimal(1, amount);
			ps.setTimestamp(2, Timestamp.valueOf(from));
			return candidates(ps, DetectType.LARGE_GIFT);
		}
	}

	// 같은 계좌·같은 규칙이 구간 안에 이미 기록됐는지 (중복 기록 방지)
	public boolean existsRecent(Connection conn, long accountId, DetectType type, LocalDateTime from) throws SQLException {
		String sql = "SELECT COUNT(*) FROM SUSPICIOUS_LOG WHERE ACCOUNT_ID = ? AND DETECT_TYPE = ? AND DETECTED_AT >= ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			ps.setString(2, type.name());
			ps.setTimestamp(3, Timestamp.valueOf(from));
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getInt(1) > 0;
			}
		}
	}

	// 이상 거래 기록
	public int insert(Connection conn, SuspiciousLogDTO dto) throws SQLException {
		String sql = "INSERT INTO SUSPICIOUS_LOG (MEMBER_ID, ACCOUNT_ID, DETECT_TYPE, REASON, TOTAL_AMOUNT) "
				+ "VALUES (?, ?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, dto.getMemberId());
			ps.setLong(2, dto.getAccountId());
			ps.setString(3, dto.getDetectType().name());
			ps.setString(4, dto.getReason());
			ps.setBigDecimal(5, dto.getTotalAmount());
			return ps.executeUpdate();
		}
	}

	// 이상 거래 목록 (관리자, 확인 안 한 것 먼저·최신순)
	public List<SuspiciousLogDTO> findAll(Connection conn, boolean uncheckedOnly) throws SQLException {
		String sql = "SELECT L.*, A.ACCOUNT_NUMBER FROM SUSPICIOUS_LOG L "
				+ "JOIN ACCOUNT A ON A.ACCOUNT_ID = L.ACCOUNT_ID "
				+ (uncheckedOnly ? "WHERE L.CHECKED_YN = 'N' " : "")
				+ "ORDER BY L.CHECKED_YN, L.LOG_ID DESC";

		List<SuspiciousLogDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				list.add(suspiciousDtoMapper(rs));
			}
		}
		return list;
	}

	// 관리자 확인 처리 (확인한 관리자·시각 기록)
	public int markChecked(Connection conn, long logId, String adminId) throws SQLException {
		String sql = "UPDATE SUSPICIOUS_LOG SET CHECKED_YN = 'Y', CHECKED_BY = ?, CHECKED_AT = CURRENT_TIMESTAMP "
				+ "WHERE LOG_ID = ? AND CHECKED_YN = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, adminId);
			ps.setLong(2, logId);
			return ps.executeUpdate();
		}
	}

	// 감지 쿼리 결과 -> 기록 후보 목록
	private List<SuspiciousLogDTO> candidates(PreparedStatement ps, DetectType type) throws SQLException {
		List<SuspiciousLogDTO> list = new ArrayList<>();

		try (ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				SuspiciousLogDTO dto = new SuspiciousLogDTO();
				dto.setAccountId(rs.getLong("ACCOUNT_ID"));
				dto.setMemberId(rs.getString("MEMBER_ID"));
				dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));
				dto.setTxCount(rs.getInt("CNT"));
				dto.setTotalAmount(rs.getBigDecimal("TOTAL"));
				dto.setDetectType(type);
				list.add(dto);
			}
		}
		return list;
	}

	// SuspiciousLogDTO로 변환
	private SuspiciousLogDTO suspiciousDtoMapper(ResultSet rs) throws SQLException {

		SuspiciousLogDTO dto = new SuspiciousLogDTO();

		dto.setLogId(rs.getLong("LOG_ID"));
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setAccountId(rs.getLong("ACCOUNT_ID"));

		// 문자열 -> ENUM값으로 변환
		dto.setDetectType(DetectType.valueOf(rs.getString("DETECT_TYPE")));

		dto.setReason(rs.getString("REASON"));
		dto.setTotalAmount(rs.getBigDecimal("TOTAL_AMOUNT"));

		// TimeStamp -> LocalDateTime으로 변환 (NULL이면 null)
		dto.setDetectedAt(rs.getObject("DETECTED_AT", LocalDateTime.class));
		dto.setCheckedAt(rs.getObject("CHECKED_AT", LocalDateTime.class));

		// CHAR(1) 'Y'/'N' -> boolean
		dto.setChecked("Y".equals(rs.getString("CHECKED_YN")));
		dto.setCheckedBy(rs.getString("CHECKED_BY"));

		// JOIN 해서 가져온 화면용 값
		dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));

		return dto;
	}
}
