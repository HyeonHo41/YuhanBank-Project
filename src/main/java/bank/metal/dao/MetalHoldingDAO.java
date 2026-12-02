package bank.metal.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;

import bank.metal.dto.MetalHoldingDTO;
import bank.metal.dto.MetalType;

// 성현작성
public class MetalHoldingDAO {

	// 내 금·은 보유량 (금 -> 은 순서, 한 번도 안 산 종류는 행이 없음)
	public List<MetalHoldingDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = "SELECT * FROM METAL_HOLDING WHERE MEMBER_ID = ? "
				+ "ORDER BY CASE METAL_TYPE WHEN 'GOLD' THEN 1 ELSE 2 END";

		List<MetalHoldingDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(metalHoldingDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 보유량 조회 행잠금용 (매도 직전, 행이 없으면 null)
	public MetalHoldingDTO findForUpdate(Connection conn, String memberId, MetalType metalType) throws SQLException {
		String sql = "SELECT * FROM METAL_HOLDING WHERE MEMBER_ID = ? AND METAL_TYPE = ? FOR UPDATE";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			ps.setString(2, metalType.name());
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return metalHoldingDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 보유 행 생성 (처음 매수하는 종류)
	public int insert(Connection conn, String memberId, MetalType metalType, BigDecimal metalAmount) throws SQLException {
		String sql = "INSERT INTO METAL_HOLDING (MEMBER_ID, METAL_TYPE, METAL_AMOUNT) VALUES (?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			ps.setString(2, metalType.name());
			ps.setBigDecimal(3, metalAmount);
			return ps.executeUpdate();
		}
	}

	// 보유량 변경 (매수·매도 후 바뀐 보유량을 그대로 저장)
	public int updateAmount(Connection conn, String memberId, MetalType metalType, BigDecimal metalAmount) throws SQLException {
		String sql = "UPDATE METAL_HOLDING SET METAL_AMOUNT = ? WHERE MEMBER_ID = ? AND METAL_TYPE = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setBigDecimal(1, metalAmount);
			ps.setString(2, memberId);
			ps.setString(3, metalType.name());
			return ps.executeUpdate();
		}
	}
	
	// MetalHoldingDTO로 변환
	private MetalHoldingDTO metalHoldingDtoMapper(ResultSet rs) throws SQLException {

		MetalHoldingDTO dto = new MetalHoldingDTO();

		dto.setMemberId(rs.getString("MEMBER_ID"));

		// 문자열 -> ENUM값으로 변환
		dto.setMetalType(MetalType.valueOf(rs.getString("METAL_TYPE")));

		dto.setMetalAmount(rs.getBigDecimal("METAL_AMOUNT"));

		return dto;
	}
}