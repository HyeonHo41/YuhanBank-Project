package bank.admin.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import bank.account.dto.AccountStatus;
import bank.account.dto.AccountType;
import bank.admin.dto.AdminAccountDTO;
import bank.admin.dto.AdminMemberDTO;
import bank.admin.dto.AdminSummaryDTO;
import bank.admin.dto.StatItemDTO;
import bank.member.dto.MemberRole;
import bank.member.dto.MemberStatus;

// 현호작성
public class AdminDAO {

	// 관리자 메인 요약 숫자 (한 번에 셈)
	public AdminSummaryDTO findSummary(Connection conn, LocalDateTime todayStart) throws SQLException {
		String sql = "SELECT "
				+ "(SELECT COUNT(*) FROM MEMBER WHERE MEMBER_STATUS != 'WITHDRAWN' AND MEMBER_ROLE = 'USER') AS MEMBERS, "
				+ "(SELECT COUNT(*) FROM MEMBER WHERE MEMBER_STATUS IN ('LOCKED', 'SUSPENDED')) AS BLOCKED, "
				+ "(SELECT COUNT(*) FROM ACCOUNT WHERE STATUS != 'CLOSED') AS ACCOUNTS, "
				+ "(SELECT NVL(SUM(BALANCE), 0) FROM ACCOUNT WHERE STATUS != 'CLOSED' "
				+ "   AND ACCOUNT_TYPE IN ('CHECKING', 'SAVINGS', 'SUBSCRIPTION')) AS DEPOSITS, "
				+ "(SELECT COUNT(*) FROM SUSPICIOUS_LOG WHERE CHECKED_YN = 'N') AS SUSPICIOUS, "
				+ "(SELECT COUNT(*) FROM INQUIRY WHERE STATUS = 'WAITING') AS INQUIRIES, "
				+ "(SELECT COUNT(*) FROM TRANSACTION_HISTORY WHERE TRANSACTION_DATE >= ?) AS TODAY_TX, "
				+ "(SELECT COUNT(*) FROM LOAN_STATUS WHERE STATUS = 'WAIT' AND IS_DELETED = 'N') AS LOAN_WAIT "
				+ "FROM DUAL";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(todayStart));
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				AdminSummaryDTO dto = new AdminSummaryDTO();
				dto.setMembers(rs.getInt("MEMBERS"));
				dto.setBlocked(rs.getInt("BLOCKED"));
				dto.setAccounts(rs.getInt("ACCOUNTS"));
				dto.setDeposits(rs.getBigDecimal("DEPOSITS"));
				dto.setSuspicious(rs.getInt("SUSPICIOUS"));
				dto.setInquiries(rs.getInt("INQUIRIES"));
				dto.setTodayTx(rs.getInt("TODAY_TX"));
				dto.setLoanWait(rs.getInt("LOAN_WAIT"));
				return dto;
			}
		}
	}

	// 회원 목록 + 계좌 수·잔액 합계 (아이디·이름 검색, 가입순)
	public List<AdminMemberDTO> findMembers(Connection conn, String keyword) throws SQLException {
		String sql = "SELECT M.MEMBER_ID, M.MEMBER_NAME, M.PHONE, M.EMAIL, M.MEMBER_ROLE, M.MEMBER_STATUS, "
				+ "M.LOGIN_FAIL_CNT, M.JOINED_AT, COUNT(A.ACCOUNT_ID) AS ACCOUNT_COUNT, NVL(SUM(A.BALANCE), 0) AS TOTAL_BALANCE "
				+ "FROM MEMBER M LEFT JOIN ACCOUNT A ON A.MEMBER_ID = M.MEMBER_ID AND A.STATUS != 'CLOSED' "
				+ "WHERE M.MEMBER_ID LIKE ? OR M.MEMBER_NAME LIKE ? "
				+ "GROUP BY M.MEMBER_ID, M.MEMBER_NAME, M.PHONE, M.EMAIL, M.MEMBER_ROLE, M.MEMBER_STATUS, "
				+ "M.LOGIN_FAIL_CNT, M.JOINED_AT "
				+ "ORDER BY M.JOINED_AT";

		// 검색어가 없으면 전체
		String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";
		List<AdminMemberDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, like);
			ps.setString(2, like);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					AdminMemberDTO dto = new AdminMemberDTO();
					dto.setMemberId(rs.getString("MEMBER_ID"));
					dto.setMemberName(rs.getString("MEMBER_NAME"));
					dto.setPhone(rs.getString("PHONE"));
					dto.setEmail(rs.getString("EMAIL"));

					// 문자열 -> ENUM값으로 변환
					dto.setMemberRole(MemberRole.valueOf(rs.getString("MEMBER_ROLE")));
					dto.setMemberStatus(MemberStatus.valueOf(rs.getString("MEMBER_STATUS")));

					dto.setLoginFailCnt(rs.getInt("LOGIN_FAIL_CNT"));
					dto.setJoinedAt(rs.getObject("JOINED_AT", LocalDateTime.class));
					dto.setAccountCount(rs.getInt("ACCOUNT_COUNT"));
					dto.setTotalBalance(rs.getBigDecimal("TOTAL_BALANCE"));
					list.add(dto);
				}
			}
		}
		return list;
	}

	// 회원 상태 변경 (정지·해제 -> 실패 횟수·잠금 시각도 초기화)
	public int updateMemberStatus(Connection conn, String memberId, MemberStatus status) throws SQLException {
		String sql = "UPDATE MEMBER SET MEMBER_STATUS = ?, LOGIN_FAIL_CNT = 0, LOCKED_UNTIL = NULL, "
				+ "UPDATED_AT = CURRENT_TIMESTAMP WHERE MEMBER_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, status.name());
			ps.setString(2, memberId);
			return ps.executeUpdate();
		}
	}

	// 전체 계좌 + 주인 이름 (계좌 번호순)
	public List<AdminAccountDTO> findAccounts(Connection conn) throws SQLException {
		String sql = "SELECT A.*, M.MEMBER_NAME FROM ACCOUNT A "
				+ "JOIN MEMBER M ON M.MEMBER_ID = A.MEMBER_ID ORDER BY A.ACCOUNT_ID";

		List<AdminAccountDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				AdminAccountDTO dto = new AdminAccountDTO();
				dto.setAccountId(rs.getLong("ACCOUNT_ID"));
				dto.setMemberId(rs.getString("MEMBER_ID"));
				dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));
				dto.setBalance(rs.getBigDecimal("BALANCE"));

				// 문자열 -> ENUM값으로 변환
				dto.setAccountType(AccountType.valueOf(rs.getString("ACCOUNT_TYPE")));
				dto.setStatus(AccountStatus.valueOf(rs.getString("STATUS")));

				dto.setPinFailCnt(rs.getInt("PIN_FAIL_CNT"));
				dto.setCreatedAt(rs.getObject("CREATED_AT", LocalDateTime.class));
				dto.setMemberName(rs.getString("MEMBER_NAME"));
				list.add(dto);
			}
		}
		return list;
	}

	// 통계 : 회원 상태별 수
	public List<StatItemDTO> statMembersByStatus(Connection conn) throws SQLException {
		String sql = "SELECT MEMBER_STATUS AS K, COUNT(*) AS CNT, 0 AS AMT FROM MEMBER "
				+ "WHERE MEMBER_ROLE = 'USER' GROUP BY MEMBER_STATUS ORDER BY 2 DESC";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			return statItems(ps);
		}
	}

	// 통계 : 계좌 종류별 수·잔액
	public List<StatItemDTO> statAccountsByType(Connection conn) throws SQLException {
		String sql = "SELECT ACCOUNT_TYPE AS K, COUNT(*) AS CNT, NVL(SUM(BALANCE), 0) AS AMT FROM ACCOUNT "
				+ "WHERE STATUS != 'CLOSED' GROUP BY ACCOUNT_TYPE ORDER BY 3 DESC";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			return statItems(ps);
		}
	}

	// 통계 : 기간 안의 거래 유형별 건수·금액
	public List<StatItemDTO> statTxByType(Connection conn, LocalDateTime from) throws SQLException {
		String sql = "SELECT TRANSACTION_TYPE AS K, COUNT(*) AS CNT, SUM(AMOUNT) AS AMT FROM TRANSACTION_HISTORY "
				+ "WHERE TRANSACTION_DATE >= ? GROUP BY TRANSACTION_TYPE ORDER BY 3 DESC";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(from));
			return statItems(ps);
		}
	}

	// 통계 : 일별 거래 건수·금액 (from 이후)
	public List<StatItemDTO> statDailyTx(Connection conn, LocalDateTime from) throws SQLException {
		String sql = "SELECT TO_CHAR(TRUNC(TRANSACTION_DATE), 'MM-DD') AS K, COUNT(*) AS CNT, SUM(AMOUNT) AS AMT "
				+ "FROM TRANSACTION_HISTORY WHERE TRANSACTION_DATE >= ? "
				+ "GROUP BY TRUNC(TRANSACTION_DATE) ORDER BY TRUNC(TRANSACTION_DATE)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(from));
			return statItems(ps);
		}
	}

	// 통계 : 상품별 합계 (항목 이름 -> 값)
	public Map<String, java.math.BigDecimal> statProducts(Connection conn) throws SQLException {
		// 대출·증여·환전·금은·청약·카드·적금·예금을 한 번에 셈
		String sql = "SELECT "
				+ "(SELECT NVL(SUM(REMAINING_AMOUNT), 0) FROM LOAN_STATUS WHERE STATUS = 'APPROVE') AS LOAN_LEFT, "
				+ "(SELECT COUNT(*) FROM LOAN_STATUS WHERE STATUS = 'APPROVE') AS LOAN_CNT, "
				+ "(SELECT COUNT(*) FROM LOAN_STATUS WHERE STATUS = 'APPROVE' AND OVERDUE_COUNT > 0) AS LOAN_OVERDUE, "
				+ "(SELECT NVL(SUM(GIFT_AMOUNT), 0) FROM GIFT) AS GIFT_TOTAL, "
				+ "(SELECT NVL(SUM(TAX_AMOUNT), 0) FROM GIFT) AS GIFT_TAX, "
				+ "(SELECT NVL(SUM(KRW_AMOUNT), 0) FROM EXCHANGE_HISTORY WHERE STATUS = 'COMPLETED') AS FX_TOTAL, "
				+ "(SELECT NVL(SUM(TOTAL_AMOUNT), 0) FROM METAL_HISTORY) AS METAL_TOTAL, "
				+ "(SELECT NVL(SUM(METAL_AMOUNT), 0) FROM METAL_HOLDING WHERE METAL_TYPE = 'GOLD') AS GOLD_G, "
				+ "(SELECT NVL(SUM(METAL_AMOUNT), 0) FROM METAL_HOLDING WHERE METAL_TYPE = 'SILVER') AS SILVER_G, "
				+ "(SELECT COUNT(*) FROM SUBSCRIPTION WHERE IS_DELETED = 'N') AS SUB_CNT, "
				+ "(SELECT COUNT(*) FROM CARD WHERE STATUS != 'CLOSED') AS CARD_CNT, "
				+ "(SELECT COUNT(*) FROM SAVINGS WHERE STATUS = 'ACTIVE') AS SAVINGS_CNT, "
				+ "(SELECT COUNT(*) FROM TERM_DEPOSIT WHERE STATUS = 'ACTIVE') AS DEPOSIT_CNT, "
				+ "(SELECT COUNT(*) FROM SUSPICIOUS_LOG) AS SUSPICIOUS_CNT "
				+ "FROM DUAL";

		Map<String, java.math.BigDecimal> map = new LinkedHashMap<>();

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			rs.next();
			// 컬럼 이름 그대로 key로 사용
			for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
				map.put(rs.getMetaData().getColumnLabel(i), rs.getBigDecimal(i));
			}
		}
		return map;
	}

	// 통계 쿼리 결과 (K, CNT, AMT) -> 목록 (화면 이름은 Service가 채움)
	private List<StatItemDTO> statItems(PreparedStatement ps) throws SQLException {
		List<StatItemDTO> list = new ArrayList<>();

		try (ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				StatItemDTO dto = new StatItemDTO();
				dto.setKey(rs.getString("K"));
				dto.setCount(rs.getInt("CNT"));
				dto.setAmount(rs.getBigDecimal("AMT"));
				list.add(dto);
			}
		}
		return list;
	}
}
