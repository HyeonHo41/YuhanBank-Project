package bank.metal.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
public class MetalHistoryDTO {

	private long metalHistoryId;          // METAL_HISTORY_PK
	private String memberId;
	private long accountId;               // 원화 계좌 (매수 출금 / 매도 입금)
	private BigDecimal metalAmount;       // 거래 중량 (g)
	private BigDecimal metalPrice;        // 1g당 적용 가격 (거래 순간의 시세)
	private BigDecimal totalAmount;       // 원화 금액
	private MetalType metalType;          // GOLD / SILVER
	private LocalDateTime metalDate;      // 거래 시각
	private MetalTradeType tradeType;     // BUY / SELL

	// 화면용 (JOIN 해서 채움)
	private String accountNumber;

	public MetalHistoryDTO() {
	}

	public long getMetalHistoryId() {
		return metalHistoryId;
	}

	public void setMetalHistoryId(long metalHistoryId) {
		this.metalHistoryId = metalHistoryId;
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

	public BigDecimal getMetalAmount() {
		return metalAmount;
	}

	public void setMetalAmount(BigDecimal metalAmount) {
		this.metalAmount = metalAmount;
	}

	public BigDecimal getMetalPrice() {
		return metalPrice;
	}

	public void setMetalPrice(BigDecimal metalPrice) {
		this.metalPrice = metalPrice;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public void setTotalAmount(BigDecimal totalAmount) {
		this.totalAmount = totalAmount;
	}

	public MetalType getMetalType() {
		return metalType;
	}

	public void setMetalType(MetalType metalType) {
		this.metalType = metalType;
	}

	public LocalDateTime getMetalDate() {
		return metalDate;
	}

	public void setMetalDate(LocalDateTime metalDate) {
		this.metalDate = metalDate;
	}

	public MetalTradeType getTradeType() {
		return tradeType;
	}

	public void setTradeType(MetalTradeType tradeType) {
		this.tradeType = tradeType;
	}

	public String getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(String accountNumber) {
		this.accountNumber = accountNumber;
	}

	@Override
	public String toString() {
		return "MetalHistoryDTO [metalHistoryId=" + metalHistoryId + ", memberId=" + memberId
				+ ", tradeType=" + tradeType + ", metalType=" + metalType
				+ ", metalAmount=" + metalAmount + ", metalPrice=" + metalPrice
				+ ", totalAmount=" + totalAmount + ", metalDate=" + metalDate + "]";
	}
}