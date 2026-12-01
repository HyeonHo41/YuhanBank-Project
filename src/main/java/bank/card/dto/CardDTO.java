package bank.card.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 현호작성
public class CardDTO {

	private long cardId;
	private long accountId;
	private String cardNumber;
	private String cardPw;
	private BigDecimal cardLimit;
	private CardStatus status;   // ACTIVE / LOCKED / CLOSED
	private LocalDateTime issuedAt;
	private LocalDateTime updatedAt;

	// 화면용 (JOIN 해서 채움)
	private String accountNumber;

	public CardDTO() {
	}

	// 정상 카드인지
	public boolean isActive() {
		return status == CardStatus.ACTIVE;
	}

	// 해지된 카드인지
	public boolean isClosed() {
		return status == CardStatus.CLOSED;
	}

	public long getCardId() {
		return cardId;
	}

	public void setCardId(long cardId) {
		this.cardId = cardId;
	}

	public long getAccountId() {
		return accountId;
	}

	public void setAccountId(long accountId) {
		this.accountId = accountId;
	}

	public String getCardNumber() {
		return cardNumber;
	}

	public void setCardNumber(String cardNumber) {
		this.cardNumber = cardNumber;
	}

	public String getCardPw() {
		return cardPw;
	}

	public void setCardPw(String cardPw) {
		this.cardPw = cardPw;
	}

	public BigDecimal getCardLimit() {
		return cardLimit;
	}

	public void setCardLimit(BigDecimal cardLimit) {
		this.cardLimit = cardLimit;
	}

	public CardStatus getStatus() {
		return status;
	}

	public void setStatus(CardStatus status) {
		this.status = status;
	}

	public LocalDateTime getIssuedAt() {
		return issuedAt;
	}

	public void setIssuedAt(LocalDateTime issuedAt) {
		this.issuedAt = issuedAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public String getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(String accountNumber) {
		this.accountNumber = accountNumber;
	}

	// 비밀번호 해시는 빼고 출력
	@Override
	public String toString() {
		return "CardDTO [cardId=" + cardId + ", accountId=" + accountId + ", cardNumber=" + cardNumber
				+ ", cardLimit=" + cardLimit + ", status=" + status + ", issuedAt=" + issuedAt + "]";
	}
}