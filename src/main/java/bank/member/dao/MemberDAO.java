package bank.member.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;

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
