package bank.gift.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.gift.dto.GiftDTO;

// 현호작성
public class GiftDAO {

	// 증여 기록
	public int insert(Connection conn, GiftDTO dto) throws SQLException {
		String sql = "INSERT INTO GIFT (FROM_ACCOUNT_ID, TO_ACCOUNT_ID, RECEIVER_NAME, GIFT_AMOUNT, "
				+ "TAX_RATE, TAX_AMOUNT, RECEIVE_AMOUNT, TRANSFER_GROUP_ID) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, dto.getFromAccountId());
			ps.setLong(2, dto.getToAccountId());
			ps.setString(3, dto.getReceiverName());
			ps.setBigDecimal(4, dto.getGiftAmount());
			ps.setBigDecimal(5, dto.getTaxRate());
			ps.setBigDecimal(6, dto.getTaxAmount());
			ps.setBigDecimal(7, dto.getReceiveAmount());
			ps.setString(8, dto.getTransferGroupId());
			return ps.executeUpdate();
		}
	}

	// 내가 보내거나 받은 증여 (최신순)
	public List<GiftDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = "SELECT G.*, FA.ACCOUNT_NUMBER AS FROM_NUMBER, TA.ACCOUNT_NUMBER AS TO_NUMBER, "
				+ "FM.MEMBER_NAME AS SENDER_NAME, CASE WHEN FA.MEMBER_ID = ? THEN 'Y' ELSE 'N' END AS SENT_YN "
				+ "FROM GIFT G "
				+ "JOIN ACCOUNT FA ON FA.ACCOUNT_ID = G.FROM_ACCOUNT_ID "
				+ "JOIN ACCOUNT TA ON TA.ACCOUNT_ID = G.TO_ACCOUNT_ID "
				+ "JOIN MEMBER FM ON FM.MEMBER_ID = FA.MEMBER_ID "
				+ "WHERE FA.MEMBER_ID = ? OR TA.MEMBER_ID = ? "
				+ "ORDER BY G.GIFT_ID DESC";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			ps.setString(2, memberId);
			ps.setString(3, memberId);

			List<GiftDTO> list = new ArrayList<>();
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(giftDtoMapper(rs));
				}
			}
			return list;
		}
	}

	// GiftDTO로 변환
	private GiftDTO giftDtoMapper(ResultSet rs) throws SQLException {
		GiftDTO dto = new GiftDTO();

		dto.setGiftId(rs.getLong("GIFT_ID"));
		dto.setFromAccountId(rs.getLong("FROM_ACCOUNT_ID"));
		dto.setToAccountId(rs.getLong("TO_ACCOUNT_ID"));
		dto.setReceiverName(rs.getString("RECEIVER_NAME"));
		dto.setGiftAmount(rs.getBigDecimal("GIFT_AMOUNT"));
		dto.setTaxRate(rs.getBigDecimal("TAX_RATE"));
		dto.setTaxAmount(rs.getBigDecimal("TAX_AMOUNT"));
		dto.setReceiveAmount(rs.getBigDecimal("RECEIVE_AMOUNT"));
		dto.setTransferGroupId(rs.getString("TRANSFER_GROUP_ID"));
		dto.setGiftDate(rs.getObject("GIFT_DATE", LocalDateTime.class));

		dto.setFromAccountNumber(rs.getString("FROM_NUMBER"));
		dto.setToAccountNumber(rs.getString("TO_NUMBER"));
		dto.setSenderName(rs.getString("SENDER_NAME"));
		dto.setSent("Y".equals(rs.getString("SENT_YN")));

		return dto;
	}
}
