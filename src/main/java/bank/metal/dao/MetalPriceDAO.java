package bank.metal.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.metal.dto.MetalPriceDTO;
import bank.metal.dto.MetalType;
import java.math.BigDecimal;

// 성현작성
public class MetalPriceDAO {

	// 종류별 최신 시세 + 직전 시세 (전광판)
	public List<MetalPriceDTO> findLatestAll(Connection conn) throws SQLException {
		// 데몬이 몇 초마다 새 행을 쌓음 -> 종류별로 PK가 가장 큰 행이 현재 시세 (RN = 1)
		// LEAD -> PK 내림차순에서 바로 다음 행 = 직전 시세
		String sql = "SELECT * FROM ("
				+ "  SELECT P.*, "
				+ "  LEAD(P.METAL_PRICE_PER_GRAM) OVER (PARTITION BY P.METAL_TYPE ORDER BY P.METAL_PRICE_PK DESC) AS PREV_PRICE, "
				+ "  ROW_NUMBER() OVER (PARTITION BY P.METAL_TYPE ORDER BY P.METAL_PRICE_PK DESC) AS RN "
				+ "  FROM METAL_PRICE P"
				+ ") WHERE RN = 1 "
				+ "ORDER BY CASE METAL_TYPE WHEN 'GOLD' THEN 1 ELSE 2 END";

		List<MetalPriceDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					MetalPriceDTO dto = metalPriceDtoMapper(rs);
					// 처음 들어간 행이면 직전 값이 없어서 NULL
					dto.setPrevPrice(rs.getBigDecimal("PREV_PRICE"));
					list.add(dto);
				}
			}
		}
		return list;
	}

	// 한 종류의 최신 시세 (매수·매도할 때 적용할 가격, 없으면 null)
	public MetalPriceDTO findLatest(Connection conn, MetalType metalType) throws SQLException {
		String sql = "SELECT * FROM METAL_PRICE WHERE METAL_TYPE = ? "
				+ "ORDER BY METAL_PRICE_PK DESC FETCH FIRST 1 ROWS ONLY";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, metalType.name());
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return metalPriceDtoMapper(rs);
				}
				return null;
			}
		}
	}
	
	// 새 시세 한 줄 기록 (시세 데몬이 몇 초마다 종류별로 호출)
	public int insert(Connection conn, MetalType metalType, BigDecimal pricePerGram) throws SQLException {
		// UPDATED_AT은 DEFAULT SYSDATE -> 넣지 않음
		String sql = "INSERT INTO METAL_PRICE (METAL_TYPE, METAL_PRICE_PER_GRAM) VALUES (?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, metalType.name());
			ps.setBigDecimal(2, pricePerGram);
			return ps.executeUpdate();
		}
	}

	// MetalPriceDTO로 변환
	private MetalPriceDTO metalPriceDtoMapper(ResultSet rs) throws SQLException {

		MetalPriceDTO dto = new MetalPriceDTO();

		dto.setMetalPriceId(rs.getLong("METAL_PRICE_PK"));

		// 문자열 -> ENUM값으로 변환
		dto.setMetalType(MetalType.valueOf(rs.getString("METAL_TYPE")));

		dto.setPricePerGram(rs.getBigDecimal("METAL_PRICE_PER_GRAM"));

		// DATE -> LocalDateTime으로 변환 (오라클 DATE는 초까지 저장)
		dto.setUpdatedAt(rs.getObject("UPDATED_AT", LocalDateTime.class));

		return dto;
	}
}