package bank.account.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.account.dto.TransactionDTO;
import bank.account.dto.TxType;

// 현호작성
public class TransactionDAO {

	// 거래내역 한 줄 기록
	public int insert(Connection conn, TransactionDTO dto) throws SQLException {
		String sql = "INSERT INTO TRANSACTION_HISTORY (ACCOUNT_ID, TRANSACTION_TYPE, AMOUNT, BALANCE_AFTER, "
				+ "RELATED_ACCOUNT_ID, TRANSFER_GROUP_ID, SOURCE_KEY, DESCRIPTION) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, dto.getAccountId());
			ps.setString(2, dto.getTransactionType().name());
			ps.setBigDecimal(3, dto.getAmount());
			ps.setBigDecimal(4, dto.getBalanceAfter());

			// 상대 계좌가 없는 거래(입금·출금)는 NULL
			if (dto.getRelatedAccountId() == null) {
				ps.setNull(5, Types.NUMERIC);
			} else {
				ps.setLong(5, dto.getRelatedAccountId());
			}

			ps.setString(6, dto.getTransferGroupId());
			ps.setString(7, dto.getSourceKey());
			ps.setString(8, dto.getDescription());
			return ps.executeUpdate();
		}
	}

	// 자동 작업 중복 실행 확인
	public boolean existsSourceKey(Connection conn, long accountId, String sourceKey) throws SQLException {
		String sql = "SELECT COUNT(*) FROM TRANSACTION_HISTORY WHERE ACCOUNT_ID = ? AND SOURCE_KEY = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			ps.setString(2, sourceKey);
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getInt(1) > 0;
			}
		}
	}

	// 기간별 거래내역 (최신순, 상대 계좌번호 포함)
	public List<TransactionDTO> findHistory(Connection conn, long accountId, LocalDate from, LocalDate to)
			throws SQLException {

		String sql = "SELECT T.*, R.ACCOUNT_NUMBER AS RELATED_ACCOUNT_NUMBER "
				+ "FROM TRANSACTION_HISTORY T "
				+ "LEFT JOIN ACCOUNT R ON R.ACCOUNT_ID = T.RELATED_ACCOUNT_ID "
				+ "WHERE T.ACCOUNT_ID = ? AND T.TRANSACTION_DATE >= ? AND T.TRANSACTION_DATE < ? "
				+ "ORDER BY T.TRANSACTION_ID DESC";

		List<TransactionDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			// from 00:00 부터 to 다음날 00:00 전까지 (to 날짜 하루 전체 포함)
			ps.setTimestamp(2, Timestamp.valueOf(from.atStartOfDay()));
			ps.setTimestamp(3, Timestamp.valueOf(to.plusDays(1).atStartOfDay()));

			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(transactionDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 오늘 이체,증여로 나간 돈 합계 (1일 이체 한도 확인)
	public BigDecimal sumOutToday(Connection conn, long accountId) throws SQLException {

		String sql = "SELECT NVL(SUM(AMOUNT), 0) FROM TRANSACTION_HISTORY "
				+ "WHERE ACCOUNT_ID = ? AND TRANSACTION_TYPE IN ('TRANSFER_OUT', 'GIFT_OUT') "
				+ "AND TRANSACTION_DATE >= ? AND SOURCE_KEY IS NULL";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			ps.setTimestamp(2, Timestamp.valueOf(LocalDate.now().atStartOfDay()));
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getBigDecimal(1);
			}
		}
	}

	// 회원의 모든 계좌 최근 거래 (최신순, limit건)
	public List<TransactionDTO> findRecentByMember(Connection conn, String memberId, int limit) throws SQLException {
		String sql = "SELECT T.*, R.ACCOUNT_NUMBER AS RELATED_ACCOUNT_NUMBER, A.ACCOUNT_NUMBER AS OWN_ACCOUNT_NUMBER "
				+ "FROM TRANSACTION_HISTORY T "
				+ "JOIN ACCOUNT A ON A.ACCOUNT_ID = T.ACCOUNT_ID "
				+ "LEFT JOIN ACCOUNT R ON R.ACCOUNT_ID = T.RELATED_ACCOUNT_ID "
				+ "WHERE A.MEMBER_ID = ? "
				+ "ORDER BY T.TRANSACTION_ID DESC FETCH FIRST ? ROWS ONLY";

		List<TransactionDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			ps.setInt(2, limit);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					TransactionDTO dto = transactionDtoMapper(rs);
					dto.setAccountNumber(rs.getString("OWN_ACCOUNT_NUMBER"));
					list.add(dto);
				}
			}
		}
		return list;
	}

	// TransactionDTO로 변환
	private TransactionDTO transactionDtoMapper(ResultSet rs) throws SQLException {

		TransactionDTO dto = new TransactionDTO();

		dto.setTransactionId(rs.getLong("TRANSACTION_ID"));
		dto.setAccountId(rs.getLong("ACCOUNT_ID"));

		// 문자열 -> ENUM값으로 변환
		dto.setTransactionType(TxType.valueOf(rs.getString("TRANSACTION_TYPE")));

		dto.setAmount(rs.getBigDecimal("AMOUNT"));
		dto.setBalanceAfter(rs.getBigDecimal("BALANCE_AFTER"));

		// NULL이면 getLong이 0을 돌려줌 -> wasNull()로 확인해서 null로
		long relatedId = rs.getLong("RELATED_ACCOUNT_ID");
		dto.setRelatedAccountId(rs.wasNull() ? null : relatedId);

		dto.setTransferGroupId(rs.getString("TRANSFER_GROUP_ID"));
		dto.setSourceKey(rs.getString("SOURCE_KEY"));
		dto.setDescription(rs.getString("DESCRIPTION"));

		// TimeStamp -> LocalDateTime으로 변환
		dto.setTransactionDate(rs.getObject("TRANSACTION_DATE", LocalDateTime.class));

		// JOIN 해서 가져온 화면용 값
		dto.setRelatedAccountNumber(rs.getString("RELATED_ACCOUNT_NUMBER"));

		return dto;
	}
}