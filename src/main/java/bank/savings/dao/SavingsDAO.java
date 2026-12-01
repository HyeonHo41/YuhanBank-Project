package bank.savings.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.savings.dto.ProductStatus;
import bank.savings.dto.SavingsDTO;
import bank.savings.dto.SavingsHistoryDTO;
import bank.savings.dto.SavingsHistoryType;

// 현호작성
public class SavingsDAO {

	// 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NUMBER = "SELECT S.*, A.ACCOUNT_NUMBER "
			+ "FROM SAVINGS S JOIN ACCOUNT A ON A.ACCOUNT_ID = S.ACCOUNT_ID ";

	// 적금 가입 -> 새 적금 번호 반환
	public long insert(Connection conn, SavingsDTO dto) throws SQLException {
		String sql = "INSERT INTO SAVINGS (ACCOUNT_ID, SAVINGS_NAME, MONTHLY_PAYMENT, INTEREST_RATE, "
				+ "START_DATE, MATURITY_DATE, NEXT_PAYMENT_AT) VALUES (?, ?, ?, ?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {"SAVINGS_ID"})) {
			ps.setLong(1, dto.getAccountId());
			ps.setString(2, dto.getSavingsName());
			ps.setBigDecimal(3, dto.getMonthlyPayment());
			ps.setBigDecimal(4, dto.getInterestRate());

			// LocalDateTime -> TIMESTAMP로 변환 (DATE 컬럼도 시각까지 저장됨)
			ps.setTimestamp(5, Timestamp.valueOf(dto.getStartDate()));
			ps.setTimestamp(6, Timestamp.valueOf(dto.getMaturityDate()));
			ps.setTimestamp(7, Timestamp.valueOf(dto.getNextPaymentAt()));
			ps.executeUpdate();

			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getLong(1);
			}
		}
	}

	// 적금 조회 행잠금용 (스케줄러 납입·만기 직전)
	public SavingsDTO findByIdForUpdate(Connection conn, long savingsId) throws SQLException {
		// OF S.STATUS -> 적금 행만 잠금 (계좌 행은 MoneyService가 잠금)
		String sql = SELECT_WITH_NUMBER + "WHERE S.SAVINGS_ID = ? FOR UPDATE OF S.STATUS";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, savingsId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return savingsDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 내 적금 조회 행잠금용 (중도 해지 직전, 남의 적금이면 null)
	public SavingsDTO findOwnedForUpdate(Connection conn, long savingsId, String memberId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE S.SAVINGS_ID = ? AND A.MEMBER_ID = ? FOR UPDATE OF S.STATUS";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, savingsId);
			ps.setString(2, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return savingsDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 내 적금 목록 + 납입 횟수·합계·받은 이자 (진행 중 먼저, 최신순)
	public List<SavingsDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = "SELECT S.*, A.ACCOUNT_NUMBER, "
				+ "(SELECT COUNT(*) FROM SAVINGS_HISTORY H WHERE H.SAVINGS_ID = S.SAVINGS_ID AND H.HISTORY_TYPE = 'PAYMENT') AS PAID_COUNT, "
				+ "(SELECT NVL(SUM(PAYMENT_AMOUNT), 0) FROM SAVINGS_HISTORY H WHERE H.SAVINGS_ID = S.SAVINGS_ID AND H.HISTORY_TYPE = 'PAYMENT') AS PAID_TOTAL, "
				+ "(SELECT NVL(SUM(PAYMENT_AMOUNT), 0) FROM SAVINGS_HISTORY H WHERE H.SAVINGS_ID = S.SAVINGS_ID AND H.HISTORY_TYPE = 'INTEREST') AS INTEREST_PAID "
				+ "FROM SAVINGS S JOIN ACCOUNT A ON A.ACCOUNT_ID = S.ACCOUNT_ID "
				+ "WHERE A.MEMBER_ID = ? "
				+ "ORDER BY CASE S.STATUS WHEN 'ACTIVE' THEN 0 ELSE 1 END, S.SAVINGS_ID DESC";

		List<SavingsDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					SavingsDTO dto = savingsDtoMapper(rs);
					dto.setPaidCount(rs.getInt("PAID_COUNT"));
					dto.setPaidTotal(rs.getBigDecimal("PAID_TOTAL"));
					dto.setInterestPaid(rs.getBigDecimal("INTEREST_PAID"));
					list.add(dto);
				}
			}
		}
		return list;
	}

	// 납입 차례가 된 적금 번호들 (스케줄러가 주기적으로 호출)
	public List<Long> findDueIds(Connection conn, LocalDateTime now) throws SQLException {
		String sql = "SELECT SAVINGS_ID FROM SAVINGS "
				+ "WHERE STATUS = 'ACTIVE' AND NEXT_PAYMENT_AT <= ? ORDER BY NEXT_PAYMENT_AT";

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

	// 지금까지 납입한 횟수
	public int countPayments(Connection conn, long savingsId) throws SQLException {
		String sql = "SELECT COUNT(*) FROM SAVINGS_HISTORY WHERE SAVINGS_ID = ? AND HISTORY_TYPE = 'PAYMENT'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, savingsId);
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getInt(1);
			}
		}
	}

	// 지금까지 납입한 원금 합계
	public BigDecimal sumPayments(Connection conn, long savingsId) throws SQLException {
		String sql = "SELECT NVL(SUM(PAYMENT_AMOUNT), 0) FROM SAVINGS_HISTORY WHERE SAVINGS_ID = ? AND HISTORY_TYPE = 'PAYMENT'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, savingsId);
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getBigDecimal(1);
			}
		}
	}

	// 다음 납입 시각 변경
	public int updateNextPayment(Connection conn, long savingsId, LocalDateTime nextPaymentAt) throws SQLException {
		String sql = "UPDATE SAVINGS SET NEXT_PAYMENT_AT = ? WHERE SAVINGS_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(nextPaymentAt));
			ps.setLong(2, savingsId);
			return ps.executeUpdate();
		}
	}

	// 적금 끝 (만기 COMPLETED / 중도 해지 CANCELLED) -> 더 이상 납입 안 함
	public int finish(Connection conn, long savingsId, ProductStatus status) throws SQLException {
		String sql = "UPDATE SAVINGS SET STATUS = ?, NEXT_PAYMENT_AT = NULL "
				+ "WHERE SAVINGS_ID = ? AND STATUS = 'ACTIVE'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, status.name());
			ps.setLong(2, savingsId);
			return ps.executeUpdate();
		}
	}

	// 적금 내역 기록 (납입 P01 · 만기 원금 END · 이자 END)
	public int insertHistory(Connection conn, long savingsId, BigDecimal amount, SavingsHistoryType type,
			String periodKey) throws SQLException {
		String sql = "INSERT INTO SAVINGS_HISTORY (SAVINGS_ID, PAYMENT_AMOUNT, HISTORY_TYPE, PERIOD_KEY) "
				+ "VALUES (?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, savingsId);
			ps.setBigDecimal(2, amount);
			ps.setString(3, type.name());
			ps.setString(4, periodKey);
			return ps.executeUpdate();
		}
	}

	// 적금 1건의 내역 (오래된 순)
	public List<SavingsHistoryDTO> findHistory(Connection conn, long savingsId) throws SQLException {
		String sql = "SELECT * FROM SAVINGS_HISTORY WHERE SAVINGS_ID = ? ORDER BY HISTORY_ID";

		List<SavingsHistoryDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, savingsId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					SavingsHistoryDTO dto = new SavingsHistoryDTO();
					dto.setHistoryId(rs.getLong("HISTORY_ID"));
					dto.setSavingsId(rs.getLong("SAVINGS_ID"));
					dto.setPaymentAmount(rs.getBigDecimal("PAYMENT_AMOUNT"));

					// 문자열 -> ENUM값으로 변환
					dto.setHistoryType(SavingsHistoryType.valueOf(rs.getString("HISTORY_TYPE")));

					dto.setPeriodKey(rs.getString("PERIOD_KEY"));
					dto.setPaymentDate(rs.getObject("PAYMENT_DATE", LocalDateTime.class));
					list.add(dto);
				}
			}
		}
		return list;
	}

	// SavingsDTO로 변환
	private SavingsDTO savingsDtoMapper(ResultSet rs) throws SQLException {

		SavingsDTO dto = new SavingsDTO();

		dto.setSavingsId(rs.getLong("SAVINGS_ID"));
		dto.setAccountId(rs.getLong("ACCOUNT_ID"));
		dto.setSavingsName(rs.getString("SAVINGS_NAME"));
		dto.setMonthlyPayment(rs.getBigDecimal("MONTHLY_PAYMENT"));
		dto.setInterestRate(rs.getBigDecimal("INTEREST_RATE"));

		// DATE·TIMESTAMP -> LocalDateTime으로 변환 (NULL이면 null)
		dto.setStartDate(rs.getObject("START_DATE", LocalDateTime.class));
		dto.setMaturityDate(rs.getObject("MATURITY_DATE", LocalDateTime.class));
		dto.setNextPaymentAt(rs.getObject("NEXT_PAYMENT_AT", LocalDateTime.class));

		// 문자열 -> ENUM값으로 변환
		dto.setStatus(ProductStatus.valueOf(rs.getString("STATUS")));

		// JOIN 해서 가져온 화면용 값
		dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));

		return dto;
	}
}