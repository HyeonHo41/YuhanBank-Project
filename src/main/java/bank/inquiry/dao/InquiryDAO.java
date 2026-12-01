package bank.inquiry.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.inquiry.dto.InquiryDTO;
import bank.inquiry.dto.InquiryStatus;

// 현호작성
public class InquiryDAO {

	// 회원 이름까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NAME = "SELECT I.*, M.MEMBER_NAME "
			+ "FROM INQUIRY I JOIN MEMBER M ON M.MEMBER_ID = I.MEMBER_ID ";

	// 문의 등록
	public int insert(Connection conn, InquiryDTO dto) throws SQLException {
		String sql = "INSERT INTO INQUIRY (MEMBER_ID, TITLE, CONTENT) VALUES (?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, dto.getMemberId());
			ps.setString(2, dto.getTitle());
			ps.setString(3, dto.getContent());
			return ps.executeUpdate();
		}
	}

	// 내 문의 목록 (최신순)
	public List<InquiryDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = SELECT_WITH_NAME + "WHERE I.MEMBER_ID = ? ORDER BY I.INQUIRY_ID DESC";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			return list(ps);
		}
	}

	// 전체 문의 목록 (관리자, 답변 대기 먼저·최신순)
	public List<InquiryDTO> findAll(Connection conn, boolean waitingOnly) throws SQLException {
		String sql = SELECT_WITH_NAME
				+ (waitingOnly ? "WHERE I.STATUS = 'WAITING' " : "")
				+ "ORDER BY CASE I.STATUS WHEN 'WAITING' THEN 0 ELSE 1 END, I.INQUIRY_ID DESC";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			return list(ps);
		}
	}

	// 문의 1건 (없으면 null)
	public InquiryDTO findById(Connection conn, long inquiryId) throws SQLException {
		String sql = SELECT_WITH_NAME + "WHERE I.INQUIRY_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, inquiryId);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? inquiryDtoMapper(rs) : null;
			}
		}
	}

	// 답변 등록 (답변 대기일 때만)
	public int answer(Connection conn, long inquiryId, String answer, String adminId) throws SQLException {
		String sql = "UPDATE INQUIRY SET ANSWER = ?, ANSWERED_BY = ?, STATUS = 'ANSWERED', ANSWERED_AT = CURRENT_TIMESTAMP "
				+ "WHERE INQUIRY_ID = ? AND STATUS = 'WAITING'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, answer);
			ps.setString(2, adminId);
			ps.setLong(3, inquiryId);
			return ps.executeUpdate();
		}
	}

	// 답변 대기 문의 수 (관리자 메인)
	public int countWaiting(Connection conn) throws SQLException {
		String sql = "SELECT COUNT(*) FROM INQUIRY WHERE STATUS = 'WAITING'";

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			rs.next();
			return rs.getInt(1);
		}
	}

	// 조회 결과 -> 목록
	private List<InquiryDTO> list(PreparedStatement ps) throws SQLException {
		List<InquiryDTO> list = new ArrayList<>();

		try (ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				list.add(inquiryDtoMapper(rs));
			}
		}
		return list;
	}

	// InquiryDTO로 변환
	private InquiryDTO inquiryDtoMapper(ResultSet rs) throws SQLException {

		InquiryDTO dto = new InquiryDTO();

		dto.setInquiryId(rs.getLong("INQUIRY_ID"));
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setTitle(rs.getString("TITLE"));
		dto.setContent(rs.getString("CONTENT"));
		dto.setAnswer(rs.getString("ANSWER"));
		dto.setAnsweredBy(rs.getString("ANSWERED_BY"));

		// 문자열 -> ENUM값으로 변환
		dto.setStatus(InquiryStatus.valueOf(rs.getString("STATUS")));

		// TimeStamp -> LocalDateTime으로 변환 (NULL이면 null)
		dto.setCreatedAt(rs.getObject("CREATED_AT", LocalDateTime.class));
		dto.setAnsweredAt(rs.getObject("ANSWERED_AT", LocalDateTime.class));

		// JOIN 해서 가져온 화면용 값
		dto.setMemberName(rs.getString("MEMBER_NAME"));

		return dto;
	}
}
