package bank.member.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import bank.member.dto.MemberDTO;
import bank.member.dto.MemberRole;
import bank.member.dto.MemberStatus;



//현호작성
public class MemberDAO {

	// Id로 회원 조회 
	public MemberDTO findById(Connection conn, String memberId) throws SQLException {
		
		String sql = "SELECT * FROM MEMBER WHERE MEMBER_ID = ?";
		
		
		try (PreparedStatement ps = conn.prepareStatement(sql)){

			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()){
				if (rs.next()) {
					return memberDtoMapper(rs);
				}
				return null;
				
			}
		} 
		
		
	}
	
	// 로그인용 Id 회원 조회 행잠금용
	public MemberDTO findByIdForUpdate(Connection conn, String memberId) throws SQLException {
		
		String sql = "SELECT * FROM MEMBER WHERE MEMBER_ID = ? FOR UPDATE";
		
		try (PreparedStatement ps = conn.prepareStatement(sql)){

			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()){
				if (rs.next()) {
					return memberDtoMapper(rs);
				}
				return null;
			}
		} 
	}
	
	
	// 회원 생성
	public int insert(Connection conn, MemberDTO dto) throws SQLException {
		String sql = "INSERT INTO MEMBER (MEMBER_ID, MEMBER_PW, MEMBER_NAME, BIRTH_DATE, PHONE, EMAIL) VALUES (?, ?, ?, ?, ?, ?)";
		
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, dto.getMemberId());
			ps.setString(2, dto.getMemberPw());
			ps.setString(3, dto.getMemberName());
			ps.setDate(4, Date.valueOf(dto.getBirthDate()));
			ps.setString(5, dto.getPhone());
			ps.setString(6, dto.getEmail());
			
			return ps.executeUpdate();
		}
	}
	
	
	// email 중복확인
	public boolean existsEmail(Connection conn, String email) throws SQLException{
		String sql = "SELECT COUNT(*) FROM MEMBER WHERE EMAIL = ?";
		
		try (PreparedStatement ps = conn.prepareStatement(sql)){
			ps.setString(1, email);
			try (ResultSet rs = ps.executeQuery()){
				rs.next();
				return rs.getInt(1) > 0;
				
				
			}
		} 
	}
	
	// email 중복확인
	public boolean existsEmailExceptMe(Connection conn, String email, String memberId) throws SQLException {
		String sql = "SELECT COUNT(*) FROM MEMBER WHERE EMAIL = ? AND MEMBER_ID != ?";
		
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, email);
			ps.setString(2, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getInt(1) > 0;
			}
		}
	}
	
	// 내 정보 수정 
	public int updateInfo(Connection conn, MemberDTO dto) throws SQLException {
		String sql = "UPDATE MEMBER SET MEMBER_NAME = ?, BIRTH_DATE = ?, PHONE = ?, EMAIL = ?, "
				+ "UPDATED_AT = CURRENT_TIMESTAMP "
				+ "WHERE MEMBER_ID = ? AND MEMBER_STATUS != 'WITHDRAWN'";
		 
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, dto.getMemberName());
			ps.setDate(2, Date.valueOf(dto.getBirthDate()));
			ps.setString(3, dto.getPhone());
			ps.setString(4, dto.getEmail());
			ps.setString(5, dto.getMemberId());
			return ps.executeUpdate();
		}
	}
	
	// 비밀번호 변경
	public int updatePassword(Connection conn, String memberId, String hashedPw) throws SQLException {
		String sql = "UPDATE MEMBER SET MEMBER_PW = ?, UPDATED_AT = CURRENT_TIMESTAMP "
				+ "WHERE MEMBER_ID = ? AND MEMBER_STATUS != 'WITHDRAWN'";
		
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, hashedPw);
			ps.setString(2, memberId);
			return ps.executeUpdate();
		}
	}

	
	
	
	// 로그인 실패 횟수 증가
	public int increaseLoginFail(Connection conn, String memberId) throws SQLException {
		String sql = "UPDATE MEMBER SET LOGIN_FAIL_CNT = LOGIN_FAIL_CNT + 1 WHERE MEMBER_ID = ?";
		
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			return ps.executeUpdate();
		}
	}
	
	// 로그인 실패 횟수 초기화
	public int resetLoginFail(Connection conn, String memberId) throws SQLException {
		String sql = "UPDATE MEMBER SET LOGIN_FAIL_CNT = 0 WHERE MEMBER_ID = ?";
		
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			return ps.executeUpdate();
		}
	}
	
	// 계정 잠금 
	public int lock(Connection conn, String memberId, LocalDateTime lockedUntil) throws SQLException {
		String sql = "UPDATE MEMBER SET MEMBER_STATUS = 'LOCKED', LOCKED_UNTIL = ? "
				+ "WHERE MEMBER_ID = ? AND MEMBER_STATUS = 'ACTIVE'";
		
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			// LocalDateTime -> TIMESTAMP로 변환
			ps.setTimestamp(1, Timestamp.valueOf(lockedUntil));
			ps.setString(2, memberId);
			return ps.executeUpdate();
		}
	}
	
	// 잠금 해제 -> 상태 ACTIVE
	public int unlock(Connection conn, String memberId) throws SQLException {
		String sql = "UPDATE MEMBER SET MEMBER_STATUS = 'ACTIVE', LOGIN_FAIL_CNT = 0, LOCKED_UNTIL = NULL "
				+ "WHERE MEMBER_ID = ? AND MEMBER_STATUS = 'LOCKED'";
		
		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			return ps.executeUpdate();
		}
	}

	// 탈퇴 전 남아 있는 상품 수 (항목 이름 -> 개수)
	public Map<String, Integer> countWithdrawBlockers(Connection conn, String memberId) throws SQLException {
		// 계좌 잔액 · 외화 잔액 · 적금 · 예금 · 대출 · 금은 · 청약 · 자동이체/예약이체를 한 번에 셈
		String sql = "SELECT "
				+ "(SELECT COUNT(*) FROM ACCOUNT WHERE MEMBER_ID = ? AND STATUS != 'CLOSED' AND BALANCE > 0) AS BALANCE_ACCOUNTS, "
				+ "(SELECT COUNT(*) FROM FOREIGN_ACCOUNT_INFO F JOIN ACCOUNT A ON A.ACCOUNT_ID = F.ACCOUNT_ID "
				+ "  WHERE A.MEMBER_ID = ? AND F.IS_DELETED = 'N' AND (F.USD > 0 OR F.JPY > 0 OR F.CNY > 0 OR F.EUR > 0)) AS FOREIGN_BALANCE, "
				+ "(SELECT COUNT(*) FROM SAVINGS S JOIN ACCOUNT A ON A.ACCOUNT_ID = S.ACCOUNT_ID "
				+ "  WHERE A.MEMBER_ID = ? AND S.STATUS = 'ACTIVE') AS SAVINGS, "
				+ "(SELECT COUNT(*) FROM TERM_DEPOSIT D JOIN ACCOUNT A ON A.ACCOUNT_ID = D.ACCOUNT_ID "
				+ "  WHERE A.MEMBER_ID = ? AND D.STATUS = 'ACTIVE') AS DEPOSITS, "
				+ "(SELECT COUNT(*) FROM LOAN_STATUS WHERE MEMBER_ID = ? AND STATUS IN ('WAIT', 'APPROVE') AND IS_DELETED = 'N') AS LOANS, "
				+ "(SELECT COUNT(*) FROM METAL_HOLDING WHERE MEMBER_ID = ? AND METAL_AMOUNT > 0) AS METALS, "
				+ "(SELECT COUNT(*) FROM SUBSCRIPTION S JOIN ACCOUNT A ON A.ACCOUNT_ID = S.SUB_ACCOUNT_ID "
				+ "  WHERE A.MEMBER_ID = ? AND S.IS_DELETED = 'N') AS SUBSCRIPTIONS, "
				+ "(SELECT COUNT(*) FROM AUTO_TRANSFER T JOIN ACCOUNT A ON A.ACCOUNT_ID = T.FROM_ACCOUNT_ID "
				+ "  WHERE A.MEMBER_ID = ? AND T.STATUS = 'ACTIVE') "
				+ "+ (SELECT COUNT(*) FROM RESERVED_TRANSFER R JOIN ACCOUNT A ON A.ACCOUNT_ID = R.FROM_ACCOUNT_ID "
				+ "  WHERE A.MEMBER_ID = ? AND R.STATUS = 'WAITING') AS TRANSFERS "
				+ "FROM DUAL";

		Map<String, Integer> counts = new LinkedHashMap<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (int i = 1; i <= 9; i++) {
				ps.setString(i, memberId);
			}
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				// 컬럼 이름 그대로 key로 사용
				for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
					counts.put(rs.getMetaData().getColumnLabel(i), rs.getInt(i));
				}
			}
		}
		return counts;
	}

	// 회원의 카드 전부 해지 (탈퇴 시)
	public int closeAllCards(Connection conn, String memberId) throws SQLException {
		String sql = "UPDATE CARD SET STATUS = 'CLOSED', UPDATED_AT = CURRENT_TIMESTAMP "
				+ "WHERE STATUS != 'CLOSED' AND ACCOUNT_ID IN (SELECT ACCOUNT_ID FROM ACCOUNT WHERE MEMBER_ID = ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			return ps.executeUpdate();
		}
	}

	// 회원의 계좌 전부 해지 (탈퇴 시, 잔액 0원 확인 후)
	public int closeAllAccounts(Connection conn, String memberId) throws SQLException {
		String sql = "UPDATE ACCOUNT SET STATUS = 'CLOSED' WHERE MEMBER_ID = ? AND STATUS != 'CLOSED'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			return ps.executeUpdate();
		}
	}

	// 회원 탈퇴 -> 상태 WITHDRAWN (행은 남기고 이메일만 비워서 같은 이메일로 다시 가입 가능)
	public int withdraw(Connection conn, String memberId) throws SQLException {
		String sql = "UPDATE MEMBER SET MEMBER_STATUS = 'WITHDRAWN', WITHDRAWN_AT = CURRENT_TIMESTAMP, "
				+ "EMAIL = NULL, UPDATED_AT = CURRENT_TIMESTAMP "
				+ "WHERE MEMBER_ID = ? AND MEMBER_STATUS != 'WITHDRAWN'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			return ps.executeUpdate();
		}
	}

	// 시간이 정해진 잠금 회원 전체 (서버 시작 시 해제 예약 복구)
	public List<MemberDTO> findLocked(Connection conn) throws SQLException {
		String sql = "SELECT * FROM MEMBER WHERE MEMBER_STATUS = 'LOCKED' AND LOCKED_UNTIL IS NOT NULL";

		List<MemberDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				list.add(memberDtoMapper(rs));
			}
		}
		return list;
	}

	// 잠금 시각이 지났을 때만 해제 (스케줄러)
	public int unlockIfExpired(Connection conn, String memberId) throws SQLException {
		String sql = "UPDATE MEMBER SET MEMBER_STATUS = 'ACTIVE', LOGIN_FAIL_CNT = 0, LOCKED_UNTIL = NULL "
				+ "WHERE MEMBER_ID = ? AND MEMBER_STATUS = 'LOCKED' AND LOCKED_UNTIL <= CURRENT_TIMESTAMP";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			return ps.executeUpdate();
		}
	}

	// MemberDTO로 변환
	private MemberDTO memberDtoMapper(ResultSet rs) throws SQLException{
		
		MemberDTO dto = new MemberDTO();
		
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setMemberPw(rs.getString("MEMBER_PW"));
		dto.setMemberName(rs.getString("MEMBER_NAME"));
		
		// DATE -> LocalDate로 변환
		Date birth = rs.getDate("BIRTH_DATE");
		dto.setBirthDate(birth == null ? null : birth.toLocalDate());

		dto.setPhone(rs.getString("PHONE"));
		dto.setEmail(rs.getString("EMAIL"));
		// 문자열 -> ENUM값으로 변환
		dto.setMemberRole(MemberRole.valueOf(rs.getString("MEMBER_ROLE")));
		dto.setMemberStatus(MemberStatus.valueOf(rs.getString("MEMBER_STATUS")));
		
		dto.setLoginFailCnt(rs.getInt("LOGIN_FAIL_CNT"));
		
		// TimeStamp -> LocalDateTime으로 변혼
		dto.setLockedUntil(rs.getObject("LOCKED_UNTIL", LocalDateTime.class));
		dto.setJoinedAt(rs.getObject("JOINED_AT", LocalDateTime.class));
		dto.setUpdatedAt(rs.getObject("UPDATED_AT", LocalDateTime.class));
		dto.setWithdrawnAt(rs.getObject("WITHDRAWN_AT", LocalDateTime.class));
		
		
		return dto;
	}
}
