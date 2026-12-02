package bank.loan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;

import bank.loan.dto.LoanDTO;
import bank.loan.dto.LoanStatus;

// 성현작성
public class LoanDAO {

	// 계좌번호까지 같이 읽는 공통 SELECT
	private static final String SELECT_WITH_NUMBER = "SELECT L.*, A.ACCOUNT_NUMBER "
			+ "FROM LOAN_STATUS L "
			+ "JOIN ACCOUNT A ON A.ACCOUNT_ID = L.ACCOUNT_ID ";

	// 내 대출 목록 (최신순, 삭제 표시된 대출 제외)
	public List<LoanDTO> findByMember(Connection conn, String memberId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE L.MEMBER_ID = ? AND L.IS_DELETED = 'N' ORDER BY L.LOAN_ID DESC";

		List<LoanDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(loanDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 대출 1건 조회
	public LoanDTO findById(Connection conn, long loanId) throws SQLException {
		String sql = SELECT_WITH_NUMBER + "WHERE L.LOAN_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, loanId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return loanDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 대출 조회 행잠금용 (심사 결과 반영·이자 차감·상환 직전)
	public LoanDTO findByIdForUpdate(Connection conn, long loanId) throws SQLException {
		// OF L.STATUS -> 대출 행만 잠금 (계좌 행은 MoneyService가 잠금)
		String sql = SELECT_WITH_NUMBER + "WHERE L.LOAN_ID = ? FOR UPDATE OF L.STATUS";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, loanId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					return loanDtoMapper(rs);
				}
				return null;
			}
		}
	}

	// 심사 중인 대출 번호들 (서버 시작 시 심사 스레드 다시 시작)
	public List<Long> findWaitingIds(Connection conn) throws SQLException {
		String sql = "SELECT LOAN_ID FROM LOAN_STATUS "
				+ "WHERE STATUS = 'WAIT' AND IS_DELETED = 'N' ORDER BY LOAN_ID";

		List<Long> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(rs.getLong(1));
				}
			}
		}
		return list;
	}

	// 이자 차감 차례가 된 대출 번호들 (이자 스케줄러가 주기적으로 호출)
	public List<Long> findDueInterestIds(Connection conn, LocalDateTime now) throws SQLException {
		String sql = "SELECT LOAN_ID FROM LOAN_STATUS "
				+ "WHERE STATUS = 'APPROVE' AND IS_DELETED = 'N' AND NEXT_INTEREST_AT <= ? "
				+ "ORDER BY NEXT_INTEREST_AT";

		List<Long> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(now));
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(rs.getLong(1));
				}
			}
		}
		return list;
	}
	
	// 진행 중인 대출(심사 중·상환 중)이 있는지 (1인 1건 확인)
	public boolean existsOngoing(Connection conn, String memberId) throws SQLException {
		String sql = "SELECT COUNT(*) FROM LOAN_STATUS "
				+ "WHERE MEMBER_ID = ? AND STATUS IN ('WAIT', 'APPROVE') AND IS_DELETED = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getInt(1) > 0;
			}
		}
	}

	// 연체 중인 다른 대출이 있는지 (심사 거절 조건)
	public boolean existsOverdue(Connection conn, String memberId, long exceptLoanId) throws SQLException {
		String sql = "SELECT COUNT(*) FROM LOAN_STATUS "
				+ "WHERE MEMBER_ID = ? AND LOAN_ID != ? AND STATUS = 'APPROVE' AND OVERDUE_COUNT > 0 AND IS_DELETED = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			ps.setLong(2, exceptLoanId);
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getInt(1) > 0;
			}
		}
	}
	
	// 대출 신청 기록 (심사 중) -> 새 대출 번호 반환
	public long insert(Connection conn, LoanDTO dto) throws SQLException {
		// STATUS 는 DEFAULT 'WAIT', APPLIED_AT 은 DEFAULT CURRENT_TIMESTAMP -> 넣지 않음
		// 이율은 심사 때 확정 -> 신청 시점에는 0
		String sql = "INSERT INTO LOAN_STATUS (MEMBER_ID, INTEREST_RATE, LOAN_ORIGINAL_AMOUNT, REMAINING_AMOUNT, "
				+ "ACCOUNT_ID, LOAN_MONTHS) VALUES (?, 0, ?, ?, ?, ?)";

		// 오라클은 돌려받을 컬럼 이름을 직접 지정
		try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {"LOAN_ID"})) {
			ps.setString(1, dto.getMemberId());
			ps.setBigDecimal(2, dto.getOriginalAmount());
			ps.setBigDecimal(3, dto.getOriginalAmount());   // 아직 안 갚았으니 남은 원금 = 신청액
			ps.setLong(4, dto.getAccountId());
			ps.setInt(5, dto.getLoanMonths());
			ps.executeUpdate();

			try (ResultSet keys = ps.getGeneratedKeys()) {
				keys.next();
				return keys.getLong(1);
			}
		}
	}
	
	// 심사 승인 -> 이율·실행 시각·만기·첫 이자 차감 시각 확정 (심사 중일 때만)
	public int approve(Connection conn, long loanId, BigDecimal interestRate, LocalDateTime loanDate,
			LocalDateTime dueDate, LocalDateTime nextInterestAt) throws SQLException {
		// LOAN_DATE·DUE_DATE 는 DATE 컬럼이지만 Timestamp 로 넣으면 초까지 저장 (가속 시간 1개월 = 60초)
		String sql = "UPDATE LOAN_STATUS SET STATUS = 'APPROVE', INTEREST_RATE = ?, "
				+ "LOAN_DATE = ?, DUE_DATE = ?, NEXT_INTEREST_AT = ? "
				+ "WHERE LOAN_ID = ? AND STATUS = 'WAIT'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setBigDecimal(1, interestRate);
			ps.setTimestamp(2, Timestamp.valueOf(loanDate));
			ps.setTimestamp(3, Timestamp.valueOf(dueDate));
			ps.setTimestamp(4, Timestamp.valueOf(nextInterestAt));
			ps.setLong(5, loanId);
			return ps.executeUpdate();
		}
	}

	// 심사 거절 + 사유 (심사 중일 때만)
	public int reject(Connection conn, long loanId, String rejectReason) throws SQLException {
		String sql = "UPDATE LOAN_STATUS SET STATUS = 'REJECT', REJECT_REASON = ? "
				+ "WHERE LOAN_ID = ? AND STATUS = 'WAIT'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, rejectReason);
			ps.setLong(2, loanId);
			return ps.executeUpdate();
		}
	}
	
	// 이번 회차 이자 납부 완료 -> 다음 이자 차감 시각만 (상환 중일 때만)
	public int markInterest(Connection conn, long loanId, LocalDateTime nextInterestAt) throws SQLException {
		String sql = "UPDATE LOAN_STATUS SET NEXT_INTEREST_AT = ? "
				+ "WHERE LOAN_ID = ? AND STATUS = 'APPROVE'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(nextInterestAt));
			ps.setLong(2, loanId);
			return ps.executeUpdate();
		}
	}

	// 이번 회차 연체 (잔액 부족) -> 연체 횟수 +1 + 다음 이자 차감 시각 (상환 중일 때만)
	public int markOverdue(Connection conn, long loanId, LocalDateTime nextInterestAt) throws SQLException {
		String sql = "UPDATE LOAN_STATUS SET OVERDUE_COUNT = OVERDUE_COUNT + 1, NEXT_INTEREST_AT = ? "
				+ "WHERE LOAN_ID = ? AND STATUS = 'APPROVE'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setTimestamp(1, Timestamp.valueOf(nextInterestAt));
			ps.setLong(2, loanId);
			return ps.executeUpdate();
		}
	}

	// 원금 상환 -> 남은 원금 + 상태 (0원이 되면 REPAID, 상환 중일 때만)
	public int repay(Connection conn, long loanId, BigDecimal remainingAmount, LoanStatus status) throws SQLException {
		String sql = "UPDATE LOAN_STATUS SET REMAINING_AMOUNT = ?, STATUS = ? "
				+ "WHERE LOAN_ID = ? AND STATUS = 'APPROVE'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setBigDecimal(1, remainingAmount);
			ps.setString(2, status.name());
			ps.setLong(3, loanId);
			return ps.executeUpdate();
		}
	}
	
	// LoanDTO로 변환
	private LoanDTO loanDtoMapper(ResultSet rs) throws SQLException {

		LoanDTO dto = new LoanDTO();

		dto.setLoanId(rs.getLong("LOAN_ID"));
		dto.setMemberId(rs.getString("MEMBER_ID"));
		dto.setInterestRate(rs.getBigDecimal("INTEREST_RATE"));
		dto.setOriginalAmount(rs.getBigDecimal("LOAN_ORIGINAL_AMOUNT"));
		dto.setRemainingAmount(rs.getBigDecimal("REMAINING_AMOUNT"));
		dto.setAccountId(rs.getLong("ACCOUNT_ID"));
		dto.setLoanMonths(rs.getInt("LOAN_MONTHS"));
		dto.setOverdueCount(rs.getInt("OVERDUE_COUNT"));
		dto.setRejectReason(rs.getString("REJECT_REASON"));

		// CHAR(1) 'Y' / 'N' -> boolean으로 변환
		dto.setDeleted("Y".equals(rs.getString("IS_DELETED")));

		// 문자열 -> ENUM값으로 변환
		dto.setStatus(LoanStatus.valueOf(rs.getString("STATUS")));

		// TIMESTAMP·DATE -> LocalDateTime으로 변환 (NULL이면 null, 오라클 DATE는 초까지 저장)
		dto.setAppliedAt(rs.getObject("APPLIED_AT", LocalDateTime.class));
		dto.setLoanDate(rs.getObject("LOAN_DATE", LocalDateTime.class));
		dto.setDueDate(rs.getObject("DUE_DATE", LocalDateTime.class));
		dto.setNextInterestAt(rs.getObject("NEXT_INTEREST_AT", LocalDateTime.class));

		// JOIN 해서 가져온 화면용 값
		dto.setAccountNumber(rs.getString("ACCOUNT_NUMBER"));

		return dto;
	}
}