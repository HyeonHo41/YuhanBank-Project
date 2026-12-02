package bank.gift.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 현호작성
public class GiftDTO {

	private long giftId;
	private long fromAccountId;
	private long toAccountId;
	private String receiverName;      // 보내는 사람이 입력한 받는 분 이름
	private BigDecimal giftAmount;    // 증여 원금 (출금액)
	private BigDecimal taxRate;       // 차감률 %
	private BigDecimal taxAmount;     // 차감액
	private BigDecimal receiveAmount; // 받는 분 입금액
	private String transferGroupId;
	private LocalDateTime giftDate;

	// 화면용 (JOIN 해서 채움)
	private String fromAccountNumber;
	private String toAccountNumber;
	private String senderName;
	private boolean sent;             // 내가 보낸 증여인지

	public GiftDTO() {
	}

	public long getGiftId() {
		return giftId;
	}

	public void setGiftId(long giftId) {
		this.giftId = giftId;
	}

	public long getFromAccountId() {
		return fromAccountId;
	}

	public void setFromAccountId(long fromAccountId) {
		this.fromAccountId = fromAccountId;
	}

	public long getToAccountId() {
		return toAccountId;
	}

	public void setToAccountId(long toAccountId) {
		this.toAccountId = toAccountId;
	}

	public String getReceiverName() {
		return receiverName;
	}

	public void setReceiverName(String receiverName) {
		this.receiverName = receiverName;
	}

	public BigDecimal getGiftAmount() {
		return giftAmount;
	}

	public void setGiftAmount(BigDecimal giftAmount) {
		this.giftAmount = giftAmount;
	}

	public BigDecimal getTaxRate() {
		return taxRate;
	}

	public void setTaxRate(BigDecimal taxRate) {
		this.taxRate = taxRate;
	}

	public BigDecimal getTaxAmount() {
		return taxAmount;
	}

	public void setTaxAmount(BigDecimal taxAmount) {
		this.taxAmount = taxAmount;
	}

	public BigDecimal getReceiveAmount() {
		return receiveAmount;
	}

	public void setReceiveAmount(BigDecimal receiveAmount) {
		this.receiveAmount = receiveAmount;
	}

	public String getTransferGroupId() {
		return transferGroupId;
	}

	public void setTransferGroupId(String transferGroupId) {
		this.transferGroupId = transferGroupId;
	}

	public LocalDateTime getGiftDate() {
		return giftDate;
	}

	public void setGiftDate(LocalDateTime giftDate) {
		this.giftDate = giftDate;
	}

	public String getFromAccountNumber() {
		return fromAccountNumber;
	}

	public void setFromAccountNumber(String fromAccountNumber) {
		this.fromAccountNumber = fromAccountNumber;
	}

	public String getToAccountNumber() {
		return toAccountNumber;
	}

	public void setToAccountNumber(String toAccountNumber) {
		this.toAccountNumber = toAccountNumber;
	}

	public String getSenderName() {
		return senderName;
	}

	public void setSenderName(String senderName) {
		this.senderName = senderName;
	}

	public boolean isSent() {
		return sent;
	}

	public void setSent(boolean sent) {
		this.sent = sent;
	}
}
