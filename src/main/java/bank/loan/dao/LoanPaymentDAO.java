package bank.loan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;

import bank.loan.dto.LoanPaymentDTO;

// 성현작성
public class LoanPaymentDAO {

	// 대출 1건의 이자 납부 내역 (최신순)
	public List<LoanPaymentDTO> findByLoan(Connection conn, long loanId) throws SQLException {
		String sql = "SELECT * FROM LOAN_PAYMENT WHERE LOAN_ID = ? ORDER BY LOAN_PK DESC";

		List<LoanPaymentDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, loanId);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(loanPaymentDtoMapper(rs));
				}
			}
		}
		return list;
	}
	
	// 이자 납부 기록 (이자 차감과 같은 트랜잭션)
	public int insert(Connection conn, long loanId, BigDecimal interestAmount) throws SQLException {
		// PAYMENT_DATE 는 DEFAULT SYSDATE -> 넣지 않음
		String sql = "INSERT INTO LOAN_PAYMENT (LOAN_ID, INTEREST_AMOUNT) VALUES (?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, loanId);
			ps.setBigDecimal(2, interestAmount);
			return ps.executeUpdate();
		}
	}
	
	// LoanPaymentDTO로 변환
	private LoanPaymentDTO loanPaymentDtoMapper(ResultSet rs) throws SQLException {

		LoanPaymentDTO dto = new LoanPaymentDTO();

		dto.setLoanPaymentId(rs.getLong("LOAN_PK"));
		dto.setLoanId(rs.getLong("LOAN_ID"));

		// DATE -> LocalDateTime으로 변환 (오라클 DATE는 초까지 저장)
		dto.setPaymentDate(rs.getObject("PAYMENT_DATE", LocalDateTime.class));

		dto.setInterestAmount(rs.getBigDecimal("INTEREST_AMOUNT"));

		return dto;
	}
}