package bank.sub.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;

import bank.sub.dto.SubPaymentDTO;

// 성현작성
public class SubPaymentDAO {

	// 청약 계좌 1개의 납입 내역 (최신순)
	public List<SubPaymentDTO> findBySubAccount(Connection conn, long subAccountId) throws SQLException {
		String sql = "SELECT * FROM SUBSCRIPTION_PAYMENT WHERE SUB_ACCOUNT_ID = ? ORDER BY SUB_PAY_PK DESC";

		List<SubPaymentDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, subAccountId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(subPaymentDtoMapper(rs));
				}
			}
		}
		return list;
	}
	
	// 납입 기록 (자동 납입 이체와 같은 트랜잭션)
	public int insert(Connection conn, String memberId, long subAccountId, BigDecimal paymentAmount) throws SQLException {
		// SUB_PAYMENT_DATE 는 DEFAULT SYSDATE -> 넣지 않음
		String sql = "INSERT INTO SUBSCRIPTION_PAYMENT (MEMBER_ID, SUB_ACCOUNT_ID, SUB_PAYMENT_AMOUNT) VALUES (?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			ps.setLong(2, subAccountId);
			ps.setBigDecimal(3, paymentAmount);
			return ps.executeUpdate();
		}
	}
	
	// SubPaymentDTO로 변환
	private SubPaymentDTO subPaymentDtoMapper(ResultSet rs) throws SQLException {

		SubPaymentDTO dto = new SubPaymentDTO();

		dto.setSubPaymentId(rs.getLong("SUB_PAY_PK"));
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setSubAccountId(rs.getLong("SUB_ACCOUNT_ID"));

		// DATE -> LocalDateTime으로 변환 (오라클 DATE는 초까지 저장)
		dto.setPaymentDate(rs.getObject("SUB_PAYMENT_DATE", LocalDateTime.class));

		dto.setPaymentAmount(rs.getBigDecimal("SUB_PAYMENT_AMOUNT"));

		return dto;
	}
}