package bank.fx.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;

import bank.fx.dto.Currency;
import bank.fx.dto.ForeignAccountDTO;

// 성현작성
public class ForeignAccountDAO {

	// 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NUMBER = "SELECT F.*, A.ACCOUNT_NUMBER "
			+ "FROM FOREIGN_ACCOUNT_INFO F "
			+ "JOIN ACCOUNT A ON A.ACCOUNT_ID = F.ACCOUNT_ID ";

	// 내 외화 계좌 목록 (해지된 계좌 제외)
	public List<ForeignAccountDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE A.MEMBER_ID = ? AND F.IS_DELETED = 'N' ORDER BY F.ACCOUNT_ID";

		List<ForeignAccountDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(foreignAccountDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 외화 계좌 조회 (계좌 PK)
	public ForeignAccountDTO findById(Connection conn, long accountId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE F.ACCOUNT_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return foreignAccountDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 외화 계좌 조회 행잠금용 (환전 처리 직전)
	public ForeignAccountDTO findByIdForUpdate(Connection conn, long accountId) throws SQLException {
		// OF F.IS_DELETED -> 외화 잔액 행만 잠금 (ACCOUNT 행은 MoneyService가 잠금)
		String sql = SELECT_WITH_NUMBER + "WHERE F.ACCOUNT_ID = ? FOR UPDATE OF F.IS_DELETED";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return foreignAccountDtoMapper(rs);
				}
				return null;
			}
		}
	}
	
	// 외화 잔액 행 생성 (외화 계좌 개설 시 ACCOUNT 행을 만든 직후)
	public int insert(Connection conn, long accountId) throws SQLException {
		// USD·JPY·CNY·EUR 은 DEFAULT 0, IS_DELETED 는 DEFAULT 'N' -> 계좌 번호만 넣음
		String sql = "INSERT INTO FOREIGN_ACCOUNT_INFO (ACCOUNT_ID) VALUES (?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			return ps.executeUpdate();
		}
	}
	
	// 통화별 외화 잔액 변경 (환전 완료 시, 바뀐 뒤 잔액을 그대로 저장)
	public int updateAmount(Connection conn, long accountId, Currency currency, BigDecimal amount) throws SQLException {
		// 컬럼 이름은 ? 로 넣을 수 없음 -> 통화 ENUM 이름(USD / JPY / CNY / EUR)을 붙임
		// 화면 입력값이 아니라 ENUM 상수라서 SQL 인젝션 걱정 없음
		String sql = "UPDATE FOREIGN_ACCOUNT_INFO SET " + currency.name() + " = ? "
				+ "WHERE ACCOUNT_ID = ? AND IS_DELETED = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setBigDecimal(1, amount);
			ps.setLong(2, accountId);
			return ps.executeUpdate();
		}
	}
	
	// 외화 계좌 해지 표시 (행은 남겨 둠 -> 지난 환전 내역이 이 계좌를 참조)
	public int delete(Connection conn, long accountId) throws SQLException {
		String sql = "UPDATE FOREIGN_ACCOUNT_INFO SET IS_DELETED = 'Y' "
				+ "WHERE ACCOUNT_ID = ? AND IS_DELETED = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			return ps.executeUpdate();
		}
	}
	
	// ForeignAccountDTO로 변환
	private ForeignAccountDTO foreignAccountDtoMapper(ResultSet rs) throws SQLException {

		ForeignAccountDTO dto = new ForeignAccountDTO();

		dto.setAccountId(rs.getLong("ACCOUNT_ID"));
		dto.setUsd(rs.getBigDecimal("USD"));
		dto.setJpy(rs.getBigDecimal("JPY"));
		dto.setCny(rs.getBigDecimal("CNY"));
		dto.setEur(rs.getBigDecimal("EUR"));

		// CHAR(1) 'Y' / 'N' -> boolean으로 변환
		dto.setDeleted("Y".equals(rs.getString("IS_DELETED")));

		// JOIN 해서 가져온 화면용 값
		dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));

		return dto;
	}
}