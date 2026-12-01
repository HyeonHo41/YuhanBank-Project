package bank.card.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.card.dto.CardDTO;
import bank.card.dto.CardStatus;

// 현호작성
public class CardDAO {

	// 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NUMBER = "SELECT C.*, A.ACCOUNT_NUMBER "
			+ "FROM CARD C JOIN ACCOUNT A ON A.ACCOUNT_ID = C.ACCOUNT_ID ";

	// 새 카드번호 만들기 (시퀀스 -> 5310-0000-0000-0001)
	public String nextCardNumber(Connection conn) throws SQLException {
		String sql = "SELECT SEQ_CARD_NO.NEXTVAL FROM DUAL";

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			rs.next();
			// 시퀀스 번호를 12자리로 늘려서 4자리씩 끊음
			String digits = String.format("%012d", rs.getLong(1));
			return "5310-" + digits.substring(0, 4) + "-" + digits.substring(4, 8) + "-" + digits.substring(8);
		}
	}

	// 카드 발급 -> 새 카드 번호(PK) 반환
	public long insert(Connection conn, CardDTO dto) throws SQLException {
		String sql = "INSERT INTO CARD (ACCOUNT_ID, CARD_NUMBER, CARD_PASSWORD, CARD_LIMIT) VALUES (?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {"CARD_ID"})) {
			ps.setLong(1, dto.getAccountId());
			ps.setString(2, dto.getCardNumber());
			ps.setString(3, dto.getCardPw());
			ps.setBigDecimal(4, dto.getCardLimit());
			ps.executeUpdate();

			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getLong(1);
			}
		}
	}

	// 내 카드 조회 행잠금용 (수정·해지 직전, 남의 카드면 null)
	public CardDTO findOwnedForUpdate(Connection conn, long cardId, String memberId) throws SQLException {
		// OF C.STATUS -> 카드 행만 잠금
		String sql = SELECT_WITH_NUMBER + "WHERE C.CARD_ID = ? AND A.MEMBER_ID = ? FOR UPDATE OF C.STATUS";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, cardId);
			ps.setString(2, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return cardDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 내 카드 목록 (해지 카드는 아래쪽)
	public List<CardDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE A.MEMBER_ID = ? "
				+ "ORDER BY CASE C.STATUS WHEN 'CLOSED' THEN 1 ELSE 0 END, C.CARD_ID";

		List<CardDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(cardDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 사용 한도 변경
	public int updateLimit(Connection conn, long cardId, BigDecimal limit) throws SQLException {
		String sql = "UPDATE CARD SET CARD_LIMIT = ?, UPDATED_AT = CURRENT_TIMESTAMP "
				+ "WHERE CARD_ID = ? AND STATUS != 'CLOSED'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setBigDecimal(1, limit);
			ps.setLong(2, cardId);
			return ps.executeUpdate();
		}
	}

	// 상태 변경 (분실 정지 · 정지 해제 · 해지)
	public int updateStatus(Connection conn, long cardId, CardStatus status) throws SQLException {
		String sql = "UPDATE CARD SET STATUS = ?, UPDATED_AT = CURRENT_TIMESTAMP "
				+ "WHERE CARD_ID = ? AND STATUS != 'CLOSED'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, status.name());
			ps.setLong(2, cardId);
			return ps.executeUpdate();
		}
	}

	// 카드 비밀번호 변경
	public int updatePassword(Connection conn, long cardId, String cardPw) throws SQLException {
		String sql = "UPDATE CARD SET CARD_PASSWORD = ?, UPDATED_AT = CURRENT_TIMESTAMP "
				+ "WHERE CARD_ID = ? AND STATUS != 'CLOSED'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, cardPw);
			ps.setLong(2, cardId);
			return ps.executeUpdate();
		}
	}

	// CardDTO로 변환
	private CardDTO cardDtoMapper(ResultSet rs) throws SQLException {

		CardDTO dto = new CardDTO();

		dto.setCardId(rs.getLong("CARD_ID"));
		dto.setAccountId(rs.getLong("ACCOUNT_ID"));
		dto.setCardNumber(rs.getString("CARD_NUMBER"));
		dto.setCardPw(rs.getString("CARD_PASSWORD"));
		dto.setCardLimit(rs.getBigDecimal("CARD_LIMIT"));

		// 문자열 -> ENUM값으로 변환
		dto.setStatus(CardStatus.valueOf(rs.getString("STATUS")));

		// TimeStamp -> LocalDateTime으로 변환 (NULL이면 null)
		dto.setIssuedAt(rs.getObject("ISSUED_AT", LocalDateTime.class));
		dto.setUpdatedAt(rs.getObject("UPDATED_AT", LocalDateTime.class));

		// JOIN 해서 가져온 화면용 값
		dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));

		return dto;
	}
}