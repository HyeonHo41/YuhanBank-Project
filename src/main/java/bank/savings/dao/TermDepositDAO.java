package bank.savings.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.savings.dto.DepositInterestDTO;
import bank.savings.dto.ProductStatus;
import bank.savings.dto.TermDepositDTO;

// 현호작성
public class TermDepositDAO {

	// 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NUMBER = "SELECT D.*, A.ACCOUNT_NUMBER "
			+ "FROM TERM_DEPOSIT D JOIN ACCOUNT A ON A.ACCOUNT_ID = D.ACCOUNT_ID ";

	// 예금 가입 -> 새 예금 번호 반환
	public long insert(Connection conn, TermDepositDTO dto) throws SQLException {
		String sql = "INSERT INTO TERM_DEPOSIT (ACCOUNT_ID, PRINCIPAL, INTEREST_RATE, START_DATE, MATURITY_DATE) "
				+ "VALUES (?, ?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {"DEPOSIT_ID"})) {
			ps.setLong(1, dto.getAccountId());
			ps.setBigDecimal(2, dto.getPrincipal());
			ps.setBigDecimal(3, dto.getInterestRate());

			// LocalDateTime -> TIMESTAMP로 변환 (DATE 컬럼도 시각까지 저장됨)
			ps.setTimestamp(4, Timestamp.valueOf(dto.getStartDate()));
			ps.setTimestamp(5, Timestamp.valueOf(dto.getMaturityDate()));
			ps.executeUpdate();

			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getLong(1);
			}
		}
	}

	// 예금 조회 행잠금용 (스케줄러 이자·만기 직전)
	public TermDepositDTO findByIdForUpdate(Connection conn, long depositId) throws SQLException {
		// OF D.STATUS -> 예금 행만 잠금 (계좌 행은 MoneyService가 잠금)
		String sql = SELECT_WITH_NUMBER + "WHERE D.DEPOSIT_ID = ? FOR UPDATE OF D.STATUS";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, depositId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return depositDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 내 예금 조회 행잠금용 (중도 해지 직전, 남의 예금이면 null)
	public TermDepositDTO findOwnedForUpdate(Connection conn, long depositId, String memberId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE D.DEPOSIT_ID = ? AND A.MEMBER_ID = ? FOR UPDATE OF D.STATUS";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, depositId);
			ps.setString(2, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return depositDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 내 예금 목록 + 이자 받은 횟수·합계 (진행 중 먼저, 최신순)
	public List<TermDepositDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = "SELECT D.*, A.ACCOUNT_NUMBER, "
				+ "(SELECT COUNT(*) FROM DEPOSIT_INTEREST_HISTORY H WHERE H.DEPOSIT_ID = D.DEPOSIT_ID) AS INTEREST_COUNT, "
				+ "(SELECT NVL(SUM(INTEREST_AMOUNT), 0) FROM DEPOSIT_INTEREST_HISTORY H WHERE H.DEPOSIT_ID = D.DEPOSIT_ID) AS INTEREST_PAID "
				+ "FROM TERM_DEPOSIT D JOIN ACCOUNT A ON A.ACCOUNT_ID = D.ACCOUNT_ID "
				+ "WHERE A.MEMBER_ID = ? "
				+ "ORDER BY CASE D.STATUS WHEN 'ACTIVE' THEN 0 ELSE 1 END, D.DEPOSIT_ID DESC";

		List<TermDepositDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					TermDepositDTO dto = depositDtoMapper(rs);
					dto.setInterestCount(rs.getInt("INTEREST_COUNT"));
					dto.setInterestPaid(rs.getBigDecimal("INTEREST_PAID"));
					list.add(dto);
				}
			}
		}
		return list;
	}

	// 진행 중인 예금 번호 전체 (이자 배치가 한 번에 훑음)
	public List<Long> findActiveIds(Connection conn) throws SQLException {
		String sql = "SELECT DEPOSIT_ID FROM TERM_DEPOSIT WHERE STATUS = 'ACTIVE' ORDER BY DEPOSIT_ID";

		List<Long> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				list.add(rs.getLong(1));
			}
		}
		return list;
	}

	// 마지막으로 이자를 준 기간의 끝 (아직 없으면 null)
	public LocalDateTime findLastInterestEnd(Connection conn, long depositId) throws SQLException {
		String sql = "SELECT MAX(INTEREST_PERIOD_END) FROM DEPOSIT_INTEREST_HISTORY WHERE DEPOSIT_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, depositId);
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getObject(1, LocalDateTime.class);
			}
		}
	}

	// 이자 지급 기록 (같은 기간은 UNIQUE 제약이 막음)
	public int insertInterest(Connection conn, DepositInterestDTO dto) throws SQLException {
		String sql = "INSERT INTO DEPOSIT_INTEREST_HISTORY (DEPOSIT_ID, INTEREST_AMOUNT, INTEREST_PERIOD_START, INTEREST_PERIOD_END) "
				+ "VALUES (?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, dto.getDepositId());
			ps.setBigDecimal(2, dto.getInterestAmount());
			ps.setTimestamp(3, Timestamp.valueOf(dto.getPeriodStart()));
			ps.setTimestamp(4, Timestamp.valueOf(dto.getPeriodEnd()));
			return ps.executeUpdate();
		}
	}

	// 예금 끝 (만기 COMPLETED / 중도 해지 CANCELLED)
	public int finish(Connection conn, long depositId, ProductStatus status) throws SQLException {
		String sql = "UPDATE TERM_DEPOSIT SET STATUS = ? WHERE DEPOSIT_ID = ? AND STATUS = 'ACTIVE'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, status.name());
			ps.setLong(2, depositId);
			return ps.executeUpdate();
		}
	}

	// TermDepositDTO로 변환
	private TermDepositDTO depositDtoMapper(ResultSet rs) throws SQLException {

		TermDepositDTO dto = new TermDepositDTO();

		dto.setDepositId(rs.getLong("DEPOSIT_ID"));
		dto.setAccountId(rs.getLong("ACCOUNT_ID"));
		dto.setPrincipal(rs.getBigDecimal("PRINCIPAL"));
		dto.setInterestRate(rs.getBigDecimal("INTEREST_RATE"));

		// DATE -> LocalDateTime으로 변환 (시각까지)
		dto.setStartDate(rs.getObject("START_DATE", LocalDateTime.class));
		dto.setMaturityDate(rs.getObject("MATURITY_DATE", LocalDateTime.class));

		// 문자열 -> ENUM값으로 변환
		dto.setStatus(ProductStatus.valueOf(rs.getString("STATUS")));

		// JOIN 해서 가져온 화면용 값
		dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));

		return dto;
	}
}