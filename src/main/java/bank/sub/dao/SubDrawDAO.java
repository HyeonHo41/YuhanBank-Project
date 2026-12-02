package bank.sub.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.sql.Timestamp;

import bank.sub.dto.DrawStatus;
import bank.sub.dto.SubDrawDTO;

// 성현작성
public class SubDrawDAO {

	// 전체 회차 (최신순, 회원 화면·관리자 화면 공용)
	public List<SubDrawDTO> findAll(Connection conn) throws SQLException {
		String sql = "SELECT * FROM SUBSCRIPTION_DRAW ORDER BY DRAW_ID DESC";

		List<SubDrawDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(subDrawDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 회차 조회 행잠금용 (추첨·취소 직전)
	public SubDrawDTO findByIdForUpdate(Connection conn, long drawId) throws SQLException {
		String sql = "SELECT * FROM SUBSCRIPTION_DRAW WHERE DRAW_ID = ? FOR UPDATE";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, drawId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return subDrawDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 발표 대기 중인 회차 (서버 시작 시 스케줄러에 다시 등록)
	public List<SubDrawDTO> findWaiting(Connection conn) throws SQLException {
		String sql = "SELECT * FROM SUBSCRIPTION_DRAW WHERE STATUS = 'WAITING' ORDER BY DRAW_DATE";

		List<SubDrawDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(subDrawDtoMapper(rs));
				}
			}
		}
		return list;
	}
	
	// 회차 등록 (발표 대기) -> 새 회차 번호 반환
	public long insert(Connection conn, SubDrawDTO dto) throws SQLException {
		// STATUS 는 DEFAULT 'WAITING', CREATED_AT 은 DEFAULT CURRENT_TIMESTAMP -> 넣지 않음
		String sql = "INSERT INTO SUBSCRIPTION_DRAW (DRAW_NAME, DRAW_DATE, MIN_PAID, WINNER_COUNT) VALUES (?, ?, ?, ?)";

		// 오라클은 돌려받을 컬럼 이름을 직접 지정
		try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {"DRAW_ID"})) {
			ps.setString(1, dto.getDrawName());
			ps.setTimestamp(2, Timestamp.valueOf(dto.getDrawDate()));
			ps.setBigDecimal(3, dto.getMinPaid());
			ps.setInt(4, dto.getWinnerCount());
			ps.executeUpdate();

			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getLong(1);
			}
		}
	}

	// 발표 완료 (발표 대기일 때만)
	public int complete(Connection conn, long drawId) throws SQLException {
		String sql = "UPDATE SUBSCRIPTION_DRAW SET STATUS = 'COMPLETED' WHERE DRAW_ID = ? AND STATUS = 'WAITING'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, drawId);
			return ps.executeUpdate();
		}
	}

	// 회차 취소 (발표 대기일 때만)
	public int cancel(Connection conn, long drawId) throws SQLException {
		String sql = "UPDATE SUBSCRIPTION_DRAW SET STATUS = 'CANCELLED' WHERE DRAW_ID = ? AND STATUS = 'WAITING'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, drawId);
			return ps.executeUpdate();
		}
	}
	
	// SubDrawDTO로 변환
	private SubDrawDTO subDrawDtoMapper(ResultSet rs) throws SQLException {

		SubDrawDTO dto = new SubDrawDTO();

		dto.setDrawId(rs.getLong("DRAW_ID"));
		dto.setDrawName(rs.getString("DRAW_NAME"));
		dto.setMinPaid(rs.getBigDecimal("MIN_PAID"));
		dto.setWinnerCount(rs.getInt("WINNER_COUNT"));

		// 문자열 -> ENUM값으로 변환
		dto.setStatus(DrawStatus.valueOf(rs.getString("STATUS")));

		// TimeStamp -> LocalDateTime으로 변환
		dto.setDrawDate(rs.getObject("DRAW_DATE", LocalDateTime.class));
		dto.setCreatedAt(rs.getObject("CREATED_AT", LocalDateTime.class));

		return dto;
	}
}