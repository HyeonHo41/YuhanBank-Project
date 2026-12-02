package bank.loan.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
// 대출 이자 납부 내역 (이자 차감 스케줄러가 한 회차마다 1행)
public class LoanPaymentDTO {

	private long loanPaymentId;           // LOAN_PK
	private long loanId;
	private LocalDateTime paymentDate;    // 납부 시각
	private BigDecimal interestAmount;    // 이자 납부액

	public LoanPaymentDTO() {
	}

	public long getLoanPaymentId() {
		return loanPaymentId;
	}

	public void setLoanPaymentId(long loanPaymentId) {
		this.loanPaymentId = loanPaymentId;
	}

	public long getLoanId() {
		return loanId;
	}

	public void setLoanId(long loanId) {
		this.loanId = loanId;
	}

	public LocalDateTime getPaymentDate() {
		return paymentDate;
	}

	public void setPaymentDate(LocalDateTime paymentDate) {
		this.paymentDate = paymentDate;
	}

	public BigDecimal getInterestAmount() {
		return interestAmount;
	}

	public void setInterestAmount(BigDecimal interestAmount) {
		this.interestAmount = interestAmount;
	}

	@Override
	public String toString() {
		return "LoanPaymentDTO [loanPaymentId=" + loanPaymentId + ", loanId=" + loanId
				+ ", paymentDate=" + paymentDate + ", interestAmount=" + interestAmount + "]";
	}
}