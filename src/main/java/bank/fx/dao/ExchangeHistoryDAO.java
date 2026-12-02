package bank.fx.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.sql.Timestamp;

import bank.fx.dto.Currency;
import bank.fx.dto.ExchangeHistoryDTO;
import bank.fx.dto.ExchangeStatus;
import bank.fx.dto.ExchangeType;

// 성현작성
public class ExchangeHistoryDAO {

	// 원화·외화 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NUMBER = "SELECT H.*, KA.ACCOUNT_NUMBER AS ACCOUNT_NUMBER, "
			+ "FA.ACCOUNT_NUMBER AS FOREIGN_ACCOUNT_NUMBER "
			+ "FROM EXCHANGE_HISTORY H "
			+ "JOIN ACCOUNT KA ON KA.ACCOUNT_ID = H.ACCOUNT_ID "
			+ "JOIN ACCOUNT FA ON FA.ACCOUNT_ID = H.FOREIGN_ACCOUNT_ID ";

	// 내 환전 내역 (최신순)
	public List<ExchangeHistoryDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE H.MEMBER_ID = ? ORDER BY H.EXCHANGE_HISTORY_PK DESC";

		List<ExchangeHistoryDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(exchangeHistoryDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 환전 내역 조회 행잠금용 (처리 지연 스레드가 완료 처리 직전)
	public ExchangeHistoryDTO findByIdForUpdate(Connection conn, long exchangeHistoryId) throws SQLException {
		// OF H.STATUS -> 환전 내역 행만 잠금 (계좌 행은 MoneyService가 잠금)
		String sql = SELECT_WITH_NUMBER + "WHERE H.EXCHANGE_HISTORY_PK = ? FOR UPDATE OF H.STATUS";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, exchangeHistoryId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return exchangeHistoryDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 처리 중인 환전 번호들 (서버 시작 시 처리 스레드 다시 시작)
	public List<Long> findProcessingIds(Connection conn) throws SQLException {
		String sql = "SELECT EXCHANGE_HISTORY_PK FROM EXCHANGE_HISTORY "
				+ "WHERE STATUS = 'PROCESSING' ORDER BY EXCHANGE_HISTORY_PK";

		List<Long> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(rs.getLong(1));
				}
			}
		}
		return list;
	}
	
	// 이 외화 계좌에 처리 중인 환전이 있는지 (외화 계좌 해지 전 확인)
	public boolean existsProcessing(Connection conn, long foreignAccountId) throws SQLException {
		String sql = "SELECT COUNT(*) FROM EXCHANGE_HISTORY "
				+ "WHERE FOREIGN_ACCOUNT_ID = ? AND STATUS = 'PROCESSING'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, foreignAccountId);
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getInt(1) > 0;
			}
		}
	}
	
	// 환전 신청 기록 (처리 중 상태) -> 새 환전 내역 번호 반환
	public long insert(Connection conn, ExchangeHistoryDTO dto) throws SQLException {
		// STATUS 는 DEFAULT 'PROCESSING', EXCHANGE_DATE 는 DEFAULT SYSDATE -> 넣지 않음
		String sql = "INSERT INTO EXCHANGE_HISTORY (MEMBER_ID, ACCOUNT_ID, EXCHANGE_RATE, KRW_AMOUNT, "
				+ "EXCHANGE_AMOUNT, CURRENCY_CODE, FOREIGN_ACCOUNT_ID, EXCHANGE_TYPE) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

		// 오라클은 돌려받을 컬럼 이름을 직접 지정
		try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {"EXCHANGE_HISTORY_PK"})) {
			ps.setString(1, dto.getMemberId());
			ps.setLong(2, dto.getAccountId());
			ps.setBigDecimal(3, dto.getExchangeRate());
			ps.setBigDecimal(4, dto.getKrwAmount());
			ps.setBigDecimal(5, dto.getExchangeAmount());
			ps.setString(6, dto.getCurrency().name());
			ps.setLong(7, dto.getForeignAccountId());
			ps.setString(8, dto.getExchangeType().name());
			ps.executeUpdate();

			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getLong(1);
			}
		}
	}
	
	// 환전 완료 (처리 중일 때만)
	public int complete(Connection conn, long exchangeHistoryId) throws SQLException {
		String sql = "UPDATE EXCHANGE_HISTORY SET STATUS = 'COMPLETED', COMPLETED_AT = SYSDATE "
				+ "WHERE EXCHANGE_HISTORY_PK = ? AND STATUS = 'PROCESSING'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, exchangeHistoryId);
			return ps.executeUpdate();
		}
	}

	// 환전 실패 + 실패 이유 (처리 중일 때만)
	public int fail(Connection conn, long exchangeHistoryId, String failReason) throws SQLException {
		String sql = "UPDATE EXCHANGE_HISTORY SET STATUS = 'FAILED', COMPLETED_AT = SYSDATE, FAIL_REASON = ? "
				+ "WHERE EXCHANGE_HISTORY_PK = ? AND STATUS = 'PROCESSING'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, failReason);
			ps.setLong(2, exchangeHistoryId);
			return ps.executeUpdate();
		}
	}
	
	// ExchangeHistoryDTO로 변환
	private ExchangeHistoryDTO exchangeHistoryDtoMapper(ResultSet rs) throws SQLException {

		ExchangeHistoryDTO dto = new ExchangeHistoryDTO();

		dto.setExchangeHistoryId(rs.getLong("EXCHANGE_HISTORY_PK"));
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setAccountId(rs.getLong("ACCOUNT_ID"));
		dto.setExchangeRate(rs.getBigDecimal("EXCHANGE_RATE"));
		dto.setKrwAmount(rs.getBigDecimal("KRW_AMOUNT"));
		dto.setExchangeAmount(rs.getBigDecimal("EXCHANGE_AMOUNT"));
		dto.setForeignAccountId(rs.getLong("FOREIGN_ACCOUNT_ID"));

		// 문자열 -> ENUM값으로 변환
		dto.setCurrency(Currency.valueOf(rs.getString("CURRENCY_CODE")));
		dto.setExchangeType(ExchangeType.valueOf(rs.getString("EXCHANGE_TYPE")));
		dto.setStatus(ExchangeStatus.valueOf(rs.getString("STATUS")));

		// DATE -> LocalDateTime으로 변환 (NULL이면 null)
		dto.setExchangeDate(rs.getObject("EXCHANGE_DATE", LocalDateTime.class));
		dto.setCompletedAt(rs.getObject("COMPLETED_AT", LocalDateTime.class));

		dto.setFailReason(rs.getString("FAIL_REASON"));

		// JOIN 해서 가져온 화면용 값
		dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));
		dto.setForeignAccountNumber(rs.getString("FOREIGN_ACCOUNT_NUMBER"));

		return dto;
	}
}