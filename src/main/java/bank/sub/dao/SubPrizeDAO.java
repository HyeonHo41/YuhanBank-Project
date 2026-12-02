package bank.sub.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;

import bank.sub.dto.SubPrizeDTO;

// 성현작성
public class SubPrizeDAO {

	// 회차 이름·청약 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NAME = "SELECT R.*, D.DRAW_NAME, A.ACCOUNT_NUMBER AS SUB_NUMBER "
			+ "FROM SUBSCRIPTION_PRIZE R "
			+ "JOIN SUBSCRIPTION_DRAW D ON D.DRAW_ID = R.DRAW_ID "
			+ "JOIN ACCOUNT A ON A.ACCOUNT_ID = R.SUB_ACCOUNT_ID ";

	// 내 추첨 결과 (당첨·낙첨 모두, 최신 회차순)
	public List<SubPrizeDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = SELECT_WITH_NAME + "WHERE R.MEMBER_ID = ? ORDER BY R.DRAW_ID DESC";

		List<SubPrizeDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(subPrizeDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 회차 1개의 추첨 결과 (당첨자 먼저, 관리자 화면)
	public List<SubPrizeDTO> findByDraw(Connection conn, long drawId) throws SQLException {
		String sql = SELECT_WITH_NAME + "WHERE R.DRAW_ID = ? ORDER BY R.IS_WINNER DESC, R.SUB_ACCOUNT_ID";

		List<SubPrizeDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, drawId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(subPrizeDtoMapper(rs));
				}
			}
		}
		return list;
	}
	
	// 추첨 결과 1건 기록 (후보 1명마다 당첨·낙첨, 추첨과 같은 트랜잭션)
	public int insert(Connection conn, long drawId, String memberId, long subAccountId,
			BigDecimal winCondition, boolean winner) throws SQLException {
		// SUB_PRIZE_DATE 는 기본값이 없음 -> SYSDATE 로 발표 시각 기록
		String sql = "INSERT INTO SUBSCRIPTION_PRIZE (DRAW_ID, MEMBER_ID, SUB_ACCOUNT_ID, WIN_CONDITION, IS_WINNER, SUB_PRIZE_DATE) "
				+ "VALUES (?, ?, ?, ?, ?, SYSDATE)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, drawId);
			ps.setString(2, memberId);
			ps.setLong(3, subAccountId);
			ps.setBigDecimal(4, winCondition);

			// boolean -> CHAR(1) 'Y' / 'N' 으로 변환
			ps.setString(5, winner ? "Y" : "N");
			return ps.executeUpdate();
		}
	}
	
	// SubPrizeDTO로 변환
	private SubPrizeDTO subPrizeDtoMapper(ResultSet rs) throws SQLException {

		SubPrizeDTO dto = new SubPrizeDTO();

		dto.setSubPrizeId(rs.getLong("SUB_PRIZE_PK"));
		dto.setDrawId(rs.getLong("DRAW_ID"));
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setSubAccountId(rs.getLong("SUB_ACCOUNT_ID"));
		dto.setWinCondition(rs.getBigDecimal("WIN_CONDITION"));

		// CHAR(1) 'Y' / 'N' -> boolean으로 변환
		dto.setWinner("Y".equals(rs.getString("IS_WINNER")));

		// DATE -> LocalDateTime으로 변환 (NULL이면 null, 오라클 DATE는 초까지 저장)
		dto.setPrizeDate(rs.getObject("SUB_PRIZE_DATE", LocalDateTime.class));

		// JOIN 해서 가져온 화면용 값
		dto.setDrawName(rs.getString("DRAW_NAME"));
		dto.setSubAccountNumber(rs.getString("SUB_NUMBER"));

		return dto;
	}
}