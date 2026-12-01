package bank.card.dto;

import java.math.BigDecimal;

// 카드 정보 전달 객체.
public class CardDTO {
    private long cardId;
    private long accountId;
    private String accountNumber;
    private String cardNumber;
    private BigDecimal cardLimit;
    private String status;

    public CardDTO() { }

    public CardDTO(long cardId, long accountId, String accountNumber, String cardNumber, BigDecimal cardLimit, String status) {
        this.cardId = cardId;
        this.accountId = accountId;
        this.accountNumber = accountNumber;
        this.cardNumber = cardNumber;
        this.cardLimit = cardLimit;
        this.status = status;
    }

    public long getCardId() {
        return cardId;
    }

    public void setCardId(long cardId) {
        this.cardId = cardId;
    }

    public long cardId() {
        return cardId;
    }

    public long getAccountId() {
        return accountId;
    }

    public void setAccountId(long accountId) {
        this.accountId = accountId;
    }

    public long accountId() {
        return accountId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String accountNumber() {
        return accountNumber;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public String cardNumber() {
        return cardNumber;
    }

    public BigDecimal getCardLimit() {
        return cardLimit;
    }

    public void setCardLimit(BigDecimal cardLimit) {
        this.cardLimit = cardLimit;
    }

    public BigDecimal cardLimit() {
        return cardLimit;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String status() {
        return status;
    }
}
