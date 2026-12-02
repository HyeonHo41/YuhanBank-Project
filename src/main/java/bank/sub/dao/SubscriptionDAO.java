package bank.sub.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.sub.dto.SubscriptionDTO;

// 성현작성
public class SubscriptionDAO {

	// 청약 계좌(주인·번호·잔액·개설 시각) + 자동 납입 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_ACCOUNT = "SELECT S.*, SA.MEMBER_ID, SA.ACCOUNT_NUMBER AS SUB_NUMBER, "
			+ "SA.BALANCE, SA.CREATED_AT, PA.ACCOUNT_NUMBER AS AUTO_PAY_NUMBER ";

	// 누적 납입액·납입 횟수 (행잠금 조회에는 붙이지 않음)
	private static final String PAID_COLUMNS = ", "
			+ "(SELECT NVL(SUM(P.SUB_PAYMENT_AMOUNT), 0) FROM SUBSCRIPTION_PAYMENT P WHERE P.SUB_ACCOUNT_ID = S.SUB_ACCOUNT_ID) AS TOTAL_PAID, "
			+ "(SELECT COUNT(*) FROM SUBSCRIPTION_PAYMENT P WHERE P.SUB_ACCOUNT_ID = S.SUB_ACCOUNT_ID) AS PAID_COUNT ";

	// 자동 납입 계좌는 없을 수도 있음 -> LEFT JOIN
	private static final String FROM_JOIN = "FROM SUBSCRIPTION S "
			+ "JOIN ACCOUNT SA ON SA.ACCOUNT_ID = S.SUB_ACCOUNT_ID "
			+ "LEFT JOIN ACCOUNT PA ON PA.ACCOUNT_ID = S.AUTO_PAY_ACCOUNT_ID ";

	// 내 청약 계좌 (1인 1계좌, 해지된 계좌 제외, 없으면 null)
	public SubscriptionDTO findByMember(Connection conn, String memberId) throws SQLException {
		String sql = SELECT_WITH_ACCOUNT + PAID_COLUMNS + FROM_JOIN
				+ "WHERE SA.MEMBER_ID = ? AND S.IS_DELETED = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					SubscriptionDTO dto = subscriptionDtoMapper(rs);
					fillPaid(rs, dto);
					return dto;
				}
				return null;
			}
		}
	}

	// 청약 계좌 조회 행잠금용 (자동 납입·해지 직전)
	public SubscriptionDTO findByIdForUpdate(Connection conn, long subAccountId) throws SQLException {
		// OF S.IS_DELETED -> 청약 행만 잠금 (계좌 행은 MoneyService가 잠금)
		String sql = SELECT_WITH_ACCOUNT + FROM_JOIN
				+ "WHERE S.SUB_ACCOUNT_ID = ? FOR UPDATE OF S.IS_DELETED";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, subAccountId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return subscriptionDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 자동 납입 대상 청약 계좌 번호들 (해지 안 됨 + 자동 납입 계좌 있음, 납입 스케줄러가 주기적으로 호출)
	public List<Long> findAutoPayIds(Connection conn) throws SQLException {
		String sql = "SELECT SUB_ACCOUNT_ID FROM SUBSCRIPTION "
				+ "WHERE IS_DELETED = 'N' AND AUTO_PAY_ACCOUNT_ID IS NOT NULL ORDER BY SUB_ACCOUNT_ID";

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

	// 당첨 후보 (해지 안 됨 + 누적 납입액이 자격 이상, 추첨 스레드가 호출)
	public List<SubscriptionDTO> findCandidates(Connection conn, BigDecimal minPaid) throws SQLException {
		// TOTAL_PAID 는 SELECT 에서 만든 별칭이라 같은 단계 WHERE 에서 못 씀 -> 한 번 감싸서 조건
		String sql = "SELECT * FROM ("
				+ SELECT_WITH_ACCOUNT + PAID_COLUMNS + FROM_JOIN + "WHERE S.IS_DELETED = 'N'"
				+ ") WHERE TOTAL_PAID >= ? ORDER BY SUB_ACCOUNT_ID";

		List<SubscriptionDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setBigDecimal(1, minPaid);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					SubscriptionDTO dto = subscriptionDtoMapper(rs);
					fillPaid(rs, dto);
					list.add(dto);
				}
			}
		}
		return list;
	}
	
	// 청약 행 생성 (청약 통장 개설 시 ACCOUNT 행을 만든 직후)
	public int insert(Connection conn, long subAccountId, long autoPayAccountId, BigDecimal monthlyPayment) throws SQLException {
		// IS_DELETED 는 DEFAULT 'N' -> 넣지 않음
		String sql = "INSERT INTO SUBSCRIPTION (SUB_ACCOUNT_ID, AUTO_PAY_ACCOUNT_ID, MAX_PAYMENT) VALUES (?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, subAccountId);
			ps.setLong(2, autoPayAccountId);
			ps.setBigDecimal(3, monthlyPayment);
			return ps.executeUpdate();
		}
	}
	
	// 청약 해지 표시 (행은 남겨 둠 -> 납입 내역·추첨 결과가 이 계좌를 참조)
	public int delete(Connection conn, long subAccountId) throws SQLException {
		String sql = "UPDATE SUBSCRIPTION SET IS_DELETED = 'Y' "
				+ "WHERE SUB_ACCOUNT_ID = ? AND IS_DELETED = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, subAccountId);
			return ps.executeUpdate();
		}
	}
	
	// 누적 납입액·납입 횟수 채우기 (PAID_COLUMNS 를 붙인 조회만)
	private void fillPaid(ResultSet rs, SubscriptionDTO dto) throws SQLException {
		dto.setTotalPaid(rs.getBigDecimal("TOTAL_PAID"));
		dto.setPaidCount(rs.getInt("PAID_COUNT"));
	}

	// SubscriptionDTO로 변환
	private SubscriptionDTO subscriptionDtoMapper(ResultSet rs) throws SQLException {

		SubscriptionDTO dto = new SubscriptionDTO();

		dto.setSubAccountId(rs.getLong("SUB_ACCOUNT_ID"));

		// NULL이면 getLong이 0을 돌려줌 -> wasNull()로 확인해서 null로
		long autoPayId = rs.getLong("AUTO_PAY_ACCOUNT_ID");
		dto.setAutoPayAccountId(rs.wasNull() ? null : autoPayId);

		dto.setMonthlyPayment(rs.getBigDecimal("MAX_PAYMENT"));

		// CHAR(1) 'Y' / 'N' -> boolean으로 변환
		dto.setDeleted("Y".equals(rs.getString("IS_DELETED")));

		// JOIN 해서 가져온 화면용 값
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setSubAccountNumber(rs.getString("SUB_NUMBER"));
		dto.setAutoPayAccountNumber(rs.getString("AUTO_PAY_NUMBER"));
		dto.setBalance(rs.getBigDecimal("BALANCE"));
		dto.setOpenedAt(rs.getObject("CREATED_AT", LocalDateTime.class));

		return dto;
	}
}