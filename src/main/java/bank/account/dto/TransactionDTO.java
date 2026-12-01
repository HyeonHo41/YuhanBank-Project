package bank.account.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 현호 작성
public class TransactionDTO {

	private long transactionId;           
	private long accountId;              
	private TxType transactionType;       
	private BigDecimal amount;           
	private BigDecimal balanceAfter;     
	private Long relatedAccountId;        
	private String transferGroupId;       
	private String sourceKey;             
	private String description;       
	private LocalDateTime transactionDate; 


	private String relatedAccountNumber;  
	private String accountNumber;   // 이 거래가 일어난 내 계좌번호 (메인 최근 거래)

	public TransactionDTO() {
	}

	public long getTransactionId() {
		return transactionId;
	}

	public void setTransactionId(long transactionId) {
		this.transactionId = transactionId;
	}

	public long getAccountId() {
		return accountId;
	}

	public void setAccountId(long accountId) {
		this.accountId = accountId;
	}

	public TxType getTransactionType() {
		return transactionType;
	}

	public void setTransactionType(TxType transactionType) {
		this.transactionType = transactionType;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public void setAmount(BigDecimal amount) {
		this.amount = amount;
	}

	public BigDecimal getBalanceAfter() {
		return balanceAfter;
	}

	public void setBalanceAfter(BigDecimal balanceAfter) {
		this.balanceAfter = balanceAfter;
	}

	public Long getRelatedAccountId() {
		return relatedAccountId;
	}

	public void setRelatedAccountId(Long relatedAccountId) {
		this.relatedAccountId = relatedAccountId;
	}

	public String getTransferGroupId() {
		return transferGroupId;
	}

	public void setTransferGroupId(String transferGroupId) {
		this.transferGroupId = transferGroupId;
	}

	public String getSourceKey() {
		return sourceKey;
	}

	public void setSourceKey(String sourceKey) {
		this.sourceKey = sourceKey;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public LocalDateTime getTransactionDate() {
		return transactionDate;
	}

	public void setTransactionDate(LocalDateTime transactionDate) {
		this.transactionDate = transactionDate;
	}

	public String getRelatedAccountNumber() {
		return relatedAccountNumber;
	}

	public void setRelatedAccountNumber(String relatedAccountNumber) {
		this.relatedAccountNumber = relatedAccountNumber;
	}

	public String getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(String accountNumber) {
		this.accountNumber = accountNumber;
	}
	
	
	public TransactionDTO(long accountId, TxType transactionType, BigDecimal amount, String description) {
		this.accountId = accountId;
		this.transactionType = transactionType;
		this.amount = amount;
		this.description = description;
	}

	@Override
	public String toString() {
		return "TransactionDTO [transactionId=" + transactionId + ", accountId=" + accountId
				+ ", transactionType=" + transactionType + ", amount=" + amount
				+ ", balanceAfter=" + balanceAfter + ", relatedAccountId=" + relatedAccountId
				+ ", description=" + description + ", transactionDate=" + transactionDate + "]";
	}
}