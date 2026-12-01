package bank.account.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.account.dto.AccountDTO;
import bank.account.dto.AccountStatus;
import bank.account.dto.AccountType;

// 현호작성
public class AccountDAO {

	// 계좌 번호 조회
	public AccountDTO findById(Connection conn, long accountId) throws SQLException {
		String sql = "SELECT * FROM ACCOUNT WHERE ACCOUNT_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return accountDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 계좌 조회 행잠금용
	public AccountDTO findByIdForUpdate(Connection conn, long accountId) throws SQLException {
		String sql = "SELECT * FROM ACCOUNT WHERE ACCOUNT_ID = ? FOR UPDATE";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return accountDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 계좌번호로 조회 (이체 받는 계좌)
	public AccountDTO findByNumber(Connection conn, String accountNumber) throws SQLException {
		String sql = "SELECT * FROM ACCOUNT WHERE ACCOUNT_NUMBER = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, accountNumber);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return accountDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 내 계좌 전체 
	public List<AccountDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = "SELECT * FROM ACCOUNT WHERE MEMBER_ID = ? "
				+ "ORDER BY CASE STATUS WHEN 'CLOSED' THEN 1 ELSE 0 END, ACCOUNT_ID";

		List<AccountDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(accountDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 거래에 쓸 수 있는 내 원화 계좌 (정상 + 입출금·저축)
	public List<AccountDTO> findWonAccounts(Connection conn, String memberId) throws SQLException {
		String sql = "SELECT * FROM ACCOUNT WHERE MEMBER_ID = ? AND STATUS = 'ACTIVE' "
				+ "AND ACCOUNT_TYPE IN ('CHECKING', 'SAVINGS') ORDER BY ACCOUNT_ID";

		List<AccountDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(accountDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 계좌 생성 -> 새 계좌 번호 반환
	public long insert(Connection conn, AccountDTO dto) throws SQLException {
		// 계좌번호는 시퀀스로 생성 (110-00000001)
		String sql = "INSERT INTO ACCOUNT (MEMBER_ID, ACCOUNT_NUMBER, ACCOUNT_PASSWORD, ACCOUNT_TYPE) "
				+ "VALUES (?, '110-' || LPAD(SEQ_ACCOUNT_NO.NEXTVAL, 8, '0'), ?, ?)";

		// 오라클은 돌려받을 컬럼 이름을 직접 지정
		try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {"ACCOUNT_ID"})) {
			ps.setString(1, dto.getMemberId());
			ps.setString(2, dto.getAccountPw());
			ps.setString(3, dto.getAccountType().name());
			ps.executeUpdate();

			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getLong(1);
			}
		}
	}

	// 잔액 변경
	public int updateBalance(Connection conn, long accountId, BigDecimal balance) throws SQLException {
		String sql = "UPDATE ACCOUNT SET BALANCE = ? WHERE ACCOUNT_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setBigDecimal(1, balance);
			ps.setLong(2, accountId);
			return ps.executeUpdate();
		}
	}

	// 계좌 상태 변경 (잠금, 해지)
	public int updateStatus(Connection conn, long accountId, AccountStatus status) throws SQLException {
		String sql = "UPDATE ACCOUNT SET STATUS = ? WHERE ACCOUNT_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, status.name());
			ps.setLong(2, accountId);
			return ps.executeUpdate();
		}
	}

	// 계좌 비밀번호 실패 횟수 증가
	public int increasePinFail(Connection conn, long accountId) throws SQLException {
		String sql = "UPDATE ACCOUNT SET PIN_FAIL_CNT = PIN_FAIL_CNT + 1 WHERE ACCOUNT_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			return ps.executeUpdate();
		}
	}

	// 계좌 비밀번호 실패 횟수 초기화
	public int resetPinFail(Connection conn, long accountId) throws SQLException {
		String sql = "UPDATE ACCOUNT SET PIN_FAIL_CNT = 0 WHERE ACCOUNT_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			return ps.executeUpdate();
		}
	}

	// 잠금 해제 (관리자) -> 상태 ACTIVE
	public int unlock(Connection conn, long accountId) throws SQLException {
		String sql = "UPDATE ACCOUNT SET STATUS = 'ACTIVE', PIN_FAIL_CNT = 0 "
				+ "WHERE ACCOUNT_ID = ? AND STATUS = 'LOCKED'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			return ps.executeUpdate();
		}
	}

	// 계좌 주인 이름 (이체 확인,  증여 이름 확인)
	public String findOwnerName(Connection conn, long accountId) throws SQLException {
		String sql = "SELECT M.MEMBER_NAME FROM ACCOUNT A "
				+ "JOIN MEMBER M ON M.MEMBER_ID = A.MEMBER_ID "
				+ "WHERE A.ACCOUNT_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return rs.getString("MEMBER_NAME");
				}
				return null;
			}
		}
	}

	// 이 계좌에 연결된 모든 진행 중 상품 수 (해지 전 확인)
	public int countLinkedProducts(Connection conn, long accountId) throws SQLException {
		
		String sql = "SELECT "
				+ "  (SELECT COUNT(*) FROM SAVINGS WHERE ACCOUNT_ID = ? AND STATUS = 'ACTIVE') "
				+ "+ (SELECT COUNT(*) FROM TERM_DEPOSIT WHERE ACCOUNT_ID = ? AND STATUS = 'ACTIVE') "
				+ "+ (SELECT COUNT(*) FROM AUTO_TRANSFER WHERE (FROM_ACCOUNT_ID = ? OR TO_ACCOUNT_ID = ?) AND STATUS = 'ACTIVE') "
				+ "+ (SELECT COUNT(*) FROM RESERVED_TRANSFER WHERE (FROM_ACCOUNT_ID = ? OR TO_ACCOUNT_ID = ?) AND STATUS = 'WAITING') "
				+ "+ (SELECT COUNT(*) FROM LOAN_STATUS WHERE ACCOUNT_ID = ? AND STATUS IN ('WAIT', 'APPROVE')) "
				+ "+ (SELECT COUNT(*) FROM SUBSCRIPTION WHERE AUTO_PAY_ACCOUNT_ID = ? AND IS_DELETED = 'N') "
				+ "FROM DUAL";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			for (int i = 1; i <= 8; i++) {
				ps.setLong(i, accountId);
			}
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getInt(1);
			}
		}
	}

	// 계좌에 연결된 카드 전부 해지
	public int closeCards(Connection conn, long accountId) throws SQLException {
		String sql = "UPDATE CARD SET STATUS = 'CLOSED', UPDATED_AT = CURRENT_TIMESTAMP "
				+ "WHERE ACCOUNT_ID = ? AND STATUS != 'CLOSED'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			return ps.executeUpdate();
		}
	}

	// AccountDTO로 변환
	private AccountDTO accountDtoMapper(ResultSet rs) throws SQLException {

		AccountDTO dto = new AccountDTO();

		dto.setAccountId(rs.getLong("ACCOUNT_ID"));
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));
		dto.setAccountPw(rs.getString("ACCOUNT_PASSWORD"));
		dto.setBalance(rs.getBigDecimal("BALANCE"));

		// 문자열 -> ENUM값으로 변환
		dto.setAccountType(AccountType.valueOf(rs.getString("ACCOUNT_TYPE")));
		dto.setStatus(AccountStatus.valueOf(rs.getString("STATUS")));

		dto.setPinFailCnt(rs.getInt("PIN_FAIL_CNT"));

		// TimeStamp -> LocalDateTime으로 변환
		dto.setCreatedAt(rs.getObject("CREATED_AT", LocalDateTime.class));

		return dto;
	}
}