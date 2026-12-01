package bank.card.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.*;
import bank.common.exception.BankException;
import bank.card.dto.CardDTO;

// 카드 정보 조회 및 등록 SQL 처리.
public class CardDAO {

    public List<CardDTO> list(Connection conn, String memberId)
            throws SQLException {
        String sql = "SELECT C.CARD_ID, C.ACCOUNT_ID, A.ACCOUNT_NUMBER, "
                + "C.CARD_NUMBER, C.CARD_LIMIT, C.STATUS "
                + "FROM CARD C JOIN ACCOUNT A ON C.ACCOUNT_ID = A.ACCOUNT_ID "
                + "WHERE A.MEMBER_ID = ? ORDER BY C.CARD_ID DESC";
        List<CardDTO> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new CardDTO(
                            rs.getLong(1), rs.getLong(2), rs.getString(3),
                            rs.getString(4), rs.getBigDecimal(5), rs.getString(6)));
                }
            }
        }
        return result;
    }

    public void create(Connection conn, long accountId, String cardNumber,
            String passwordHash, BigDecimal cardLimit) throws SQLException {
        String sql = "INSERT INTO CARD "
                + "(ACCOUNT_ID, CARD_NUMBER, CARD_PASSWORD, CARD_LIMIT) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setString(2, cardNumber);
            ps.setString(3, passwordHash);
            ps.setBigDecimal(4, cardLimit);
            if (ps.executeUpdate() != 1) {
                throw new BankException("카드 발급에 실패했습니다.");
            }
        }
    }


}
