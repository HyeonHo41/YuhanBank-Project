package bank.fx.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;

import bank.fx.dto.Currency;
import bank.fx.dto.ExchangeRateDTO;

// 성현작성
public class ExchangeRateDAO {

	// 통화별 최신 환율 + 직전 환율 (전광판)
	public List<ExchangeRateDTO> findLatestAll(Connection conn) throws SQLException {
		// 데몬이 몇 초마다 새 행을 쌓음 -> 통화별로 PK가 가장 큰 행이 현재 환율 (RN = 1)
		// LEAD -> PK 내림차순에서 바로 다음 행 = 직전 환율
		String sql = "SELECT * FROM ("
				+ "  SELECT R.*, "
				+ "  LEAD(R.EXCHANGE_RATE) OVER (PARTITION BY R.CURRENCY_CODE ORDER BY R.EXCHANGE_PK DESC) AS PREV_RATE, "
				+ "  ROW_NUMBER() OVER (PARTITION BY R.CURRENCY_CODE ORDER BY R.EXCHANGE_PK DESC) AS RN "
				+ "  FROM EXCHANGE_RATE R"
				+ ") WHERE RN = 1 "
				+ "ORDER BY CASE CURRENCY_CODE WHEN 'USD' THEN 1 WHEN 'JPY' THEN 2 WHEN 'CNY' THEN 3 ELSE 4 END";

		List<ExchangeRateDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					ExchangeRateDTO dto = exchangeRateDtoMapper(rs);
					// 처음 들어간 행이면 직전 값이 없어서 NULL
					dto.setPrevRate(rs.getBigDecimal("PREV_RATE"));
					list.add(dto);
				}
			}
		}
		return list;
	}

	// 한 통화의 최신 환율 (환전할 때 적용할 환율, 없으면 null)
	public ExchangeRateDTO findLatest(Connection conn, Currency currency) throws SQLException {
		String sql = "SELECT * FROM EXCHANGE_RATE WHERE CURRENCY_CODE = ? "
				+ "ORDER BY EXCHANGE_PK DESC FETCH FIRST 1 ROWS ONLY";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, currency.name());
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return exchangeRateDtoMapper(rs);
				}
				return null;
			}
		}
	}
	
	// 새 환율 한 줄 기록 (시세 데몬이 몇 초마다 통화별로 호출)
	public int insert(Connection conn, Currency currency, BigDecimal exchangeRate) throws SQLException {
		// UPDATED_AT은 DEFAULT SYSDATE -> 넣지 않음
		String sql = "INSERT INTO EXCHANGE_RATE (CURRENCY_CODE, EXCHANGE_RATE) VALUES (?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, currency.name());
			ps.setBigDecimal(2, exchangeRate);
			return ps.executeUpdate();
		}
	}
		
	// ExchangeRateDTO로 변환
	private ExchangeRateDTO exchangeRateDtoMapper(ResultSet rs) throws SQLException {

		ExchangeRateDTO dto = new ExchangeRateDTO();

		dto.setExchangeId(rs.getLong("EXCHANGE_PK"));

		// 문자열 -> ENUM값으로 변환
		dto.setCurrency(Currency.valueOf(rs.getString("CURRENCY_CODE")));

		dto.setExchangeRate(rs.getBigDecimal("EXCHANGE_RATE"));

		// DATE -> LocalDateTime으로 변환 (오라클 DATE는 초까지 저장)
		dto.setUpdatedAt(rs.getObject("UPDATED_AT", LocalDateTime.class));

		return dto;
	}
}