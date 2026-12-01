package bank.savings.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 현호작성
public class SavingsHistoryDTO {

	private long historyId;
	private long savingsId;
	private BigDecimal paymentAmount;
	private SavingsHistoryType historyType;   // PAYMENT / INTEREST / MATURITY
	private String periodKey;   // P01, P02 ... / END
	private LocalDateTime paymentDate;

	public SavingsHistoryDTO() {
	}

	public long getHistoryId() {
		return historyId;
	}

	public void setHistoryId(long historyId) {
		this.historyId = historyId;
	}

	public long getSavingsId() {
		return savingsId;
	}

	public void setSavingsId(long savingsId) {
		this.savingsId = savingsId;
	}

	public BigDecimal getPaymentAmount() {
		return paymentAmount;
	}

	public void setPaymentAmount(BigDecimal paymentAmount) {
		this.paymentAmount = paymentAmount;
	}

	public SavingsHistoryType getHistoryType() {
		return historyType;
	}

	public void setHistoryType(SavingsHistoryType historyType) {
		this.historyType = historyType;
	}

	public String getPeriodKey() {
		return periodKey;
	}

	public void setPeriodKey(String periodKey) {
		this.periodKey = periodKey;
	}

	public LocalDateTime getPaymentDate() {
		return paymentDate;
	}

	public void setPaymentDate(LocalDateTime paymentDate) {
		this.paymentDate = paymentDate;
	}
}