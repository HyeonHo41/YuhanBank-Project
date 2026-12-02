package bank.metal.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.metal.dto.MetalHistoryDTO;
import bank.metal.dto.MetalTradeType;
import bank.metal.dto.MetalType;

// 성현작성
public class MetalHistoryDAO {

	// 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NUMBER = "SELECT H.*, A.ACCOUNT_NUMBER "
			+ "FROM METAL_HISTORY H "
			+ "JOIN ACCOUNT A ON A.ACCOUNT_ID = H.ACCOUNT_ID ";

	// 내 금·은 거래 내역 (최신순)
	public List<MetalHistoryDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE H.MEMBER_ID = ? ORDER BY H.METAL_HISTORY_PK DESC";

		List<MetalHistoryDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(metalHistoryDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 금·은 거래 기록 (매수·매도 처리와 같은 트랜잭션)
	public int insert(Connection conn, MetalHistoryDTO dto) throws SQLException {
		// METAL_DATE 는 DEFAULT SYSDATE -> 넣지 않음
		String sql = "INSERT INTO METAL_HISTORY (MEMBER_ID, ACCOUNT_ID, METAL_AMOUNT, METAL_PRICE, "
				+ "TOTAL_AMOUNT, METAL_TYPE, METAL_TRADE_TYPE) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, dto.getMemberId());
			ps.setLong(2, dto.getAccountId());
			ps.setBigDecimal(3, dto.getMetalAmount());
			ps.setBigDecimal(4, dto.getMetalPrice());
			ps.setBigDecimal(5, dto.getTotalAmount());
			ps.setString(6, dto.getMetalType().name());
			ps.setString(7, dto.getTradeType().name());
			return ps.executeUpdate();
		}
	}
	
	// MetalHistoryDTO로 변환
	private MetalHistoryDTO metalHistoryDtoMapper(ResultSet rs) throws SQLException {

		MetalHistoryDTO dto = new MetalHistoryDTO();

		dto.setMetalHistoryId(rs.getLong("METAL_HISTORY_PK"));
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setAccountId(rs.getLong("ACCOUNT_ID"));
		dto.setMetalAmount(rs.getBigDecimal("METAL_AMOUNT"));
		dto.setMetalPrice(rs.getBigDecimal("METAL_PRICE"));
		dto.setTotalAmount(rs.getBigDecimal("TOTAL_AMOUNT"));

		// 문자열 -> ENUM값으로 변환
		dto.setMetalType(MetalType.valueOf(rs.getString("METAL_TYPE")));
		dto.setTradeType(MetalTradeType.valueOf(rs.getString("METAL_TRADE_TYPE")));

		// DATE -> LocalDateTime으로 변환 (오라클 DATE는 초까지 저장)
		dto.setMetalDate(rs.getObject("METAL_DATE", LocalDateTime.class));

		// JOIN 해서 가져온 화면용 값
		dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));

		return dto;
	}
}