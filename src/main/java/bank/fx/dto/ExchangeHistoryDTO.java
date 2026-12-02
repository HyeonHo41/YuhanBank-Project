package bank.fx.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
public class ExchangeHistoryDTO {

	private long exchangeHistoryId;       // EXCHANGE_HISTORY_PK
	private String memberId;
	private long accountId;               // 원화 계좌
	private BigDecimal exchangeRate;      // 적용 환율 (신청 순간의 환율)
	private BigDecimal krwAmount;         // 원화 금액
	private BigDecimal exchangeAmount;    // 외화 금액
	private Currency currency;            // USD / JPY / CNY / EUR
	private long foreignAccountId;
	private LocalDateTime exchangeDate;   // 신청 시각
	private ExchangeType exchangeType;    // BUY / SELL
	private ExchangeStatus status;        // PROCESSING / COMPLETED / FAILED
	private LocalDateTime completedAt;
	private String failReason;

	// 화면용 (JOIN 해서 채움)
	private String accountNumber;         // 원화 계좌번호
	private String foreignAccountNumber;  // 외화 계좌번호

	public ExchangeHistoryDTO() {
	}

	// 아직 처리 중인지 (화면에서 "처리 중" 표시)
	public boolean isProcessing() {
		return status == ExchangeStatus.PROCESSING;
	}

	public long getExchangeHistoryId() {
		return exchangeHistoryId;
	}

	public void setExchangeHistoryId(long exchangeHistoryId) {
		this.exchangeHistoryId = exchangeHistoryId;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public long getAccountId() {
		return accountId;
	}

	public void setAccountId(long accountId) {
		this.accountId = accountId;
	}

	public BigDecimal getExchangeRate() {
		return exchangeRate;
	}

	public void setExchangeRate(BigDecimal exchangeRate) {
		this.exchangeRate = exchangeRate;
	}

	public BigDecimal getKrwAmount() {
		return krwAmount;
	}

	public void setKrwAmount(BigDecimal krwAmount) {
		this.krwAmount = krwAmount;
	}

	public BigDecimal getExchangeAmount() {
		return exchangeAmount;
	}

	public void setExchangeAmount(BigDecimal exchangeAmount) {
		this.exchangeAmount = exchangeAmount;
	}

	public Currency getCurrency() {
		return currency;
	}

	public void setCurrency(Currency currency) {
		this.currency = currency;
	}

	public long getForeignAccountId() {
		return foreignAccountId;
	}

	public void setForeignAccountId(long foreignAccountId) {
		this.foreignAccountId = foreignAccountId;
	}

	public LocalDateTime getExchangeDate() {
		return exchangeDate;
	}

	public void setExchangeDate(LocalDateTime exchangeDate) {
		this.exchangeDate = exchangeDate;
	}

	public ExchangeType getExchangeType() {
		return exchangeType;
	}

	public void setExchangeType(ExchangeType exchangeType) {
		this.exchangeType = exchangeType;
	}

	public ExchangeStatus getStatus() {
		return status;
	}

	public void setStatus(ExchangeStatus status) {
		this.status = status;
	}

	public LocalDateTime getCompletedAt() {
		return completedAt;
	}

	public void setCompletedAt(LocalDateTime completedAt) {
		this.completedAt = completedAt;
	}

	public String getFailReason() {
		return failReason;
	}

	public void setFailReason(String failReason) {
		this.failReason = failReason;
	}

	public String getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(String accountNumber) {
		this.accountNumber = accountNumber;
	}

	public String getForeignAccountNumber() {
		return foreignAccountNumber;
	}

	public void setForeignAccountNumber(String foreignAccountNumber) {
		this.foreignAccountNumber = foreignAccountNumber;
	}

	@Override
	public String toString() {
		return "ExchangeHistoryDTO [exchangeHistoryId=" + exchangeHistoryId + ", memberId=" + memberId
				+ ", exchangeType=" + exchangeType + ", currency=" + currency
				+ ", exchangeRate=" + exchangeRate + ", krwAmount=" + krwAmount
				+ ", exchangeAmount=" + exchangeAmount + ", status=" + status
				+ ", exchangeDate=" + exchangeDate + "]";
	}
}