package bank.savings.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 현호작성
public class DepositInterestDTO {

	private long interestId;
	private long depositId;
	private BigDecimal interestAmount;
	private LocalDateTime periodStart;
	private LocalDateTime periodEnd;
	private LocalDateTime paymentDate;

	public DepositInterestDTO() {
	}

	public long getInterestId() {
		return interestId;
	}

	public void setInterestId(long interestId) {
		this.interestId = interestId;
	}

	public long getDepositId() {
		return depositId;
	}

	public void setDepositId(long depositId) {
		this.depositId = depositId;
	}

	public BigDecimal getInterestAmount() {
		return interestAmount;
	}

	public void setInterestAmount(BigDecimal interestAmount) {
		this.interestAmount = interestAmount;
	}

	public LocalDateTime getPeriodStart() {
		return periodStart;
	}

	public void setPeriodStart(LocalDateTime periodStart) {
		this.periodStart = periodStart;
	}

	public LocalDateTime getPeriodEnd() {
		return periodEnd;
	}

	public void setPeriodEnd(LocalDateTime periodEnd) {
		this.periodEnd = periodEnd;
	}

	public LocalDateTime getPaymentDate() {
		return paymentDate;
	}

	public void setPaymentDate(LocalDateTime paymentDate) {
		this.paymentDate = paymentDate;
	}
}