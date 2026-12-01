package bank.account.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 현호작성
public class AccountDTO {

	private long accountId;               
	private String memberId;             
	private String accountNumber;        
	private String accountPw;            
	private BigDecimal balance;           
	private AccountType accountType;      // CHECKING / SAVINGS / FOREIGN / SUBSCRIPTION
	private AccountStatus status;         // ACTIVE / LOCKED / CLOSED
	private int pinFailCnt;              
	private LocalDateTime createdAt;      

	public AccountDTO() {
	}

	public boolean isActive() {
		return status == AccountStatus.ACTIVE;
	}

	public boolean isClosed() {
		return status == AccountStatus.CLOSED;
	}

	public boolean isWonAccount() {
		return accountType != null && accountType.isWon();
	}

	public long getAccountId() {
		return accountId;
	}

	public void setAccountId(long accountId) {
		this.accountId = accountId;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public String getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(String accountNumber) {
		this.accountNumber = accountNumber;
	}

	public String getAccountPw() {
		return accountPw;
	}

	public void setAccountPw(String accountPw) {
		this.accountPw = accountPw;
	}

	public BigDecimal getBalance() {
		return balance;
	}

	public void setBalance(BigDecimal balance) {
		this.balance = balance;
	}

	public AccountType getAccountType() {
		return accountType;
	}

	public void setAccountType(AccountType accountType) {
		this.accountType = accountType;
	}

	public AccountStatus getStatus() {
		return status;
	}

	public void setStatus(AccountStatus status) {
		this.status = status;
	}

	public int getPinFailCnt() {
		return pinFailCnt;
	}

	public void setPinFailCnt(int pinFailCnt) {
		this.pinFailCnt = pinFailCnt;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	@Override
	public String toString() {
		return "AccountDTO [accountId=" + accountId + ", memberId=" + memberId
				+ ", accountNumber=" + accountNumber + ", balance=" + balance
				+ ", accountType=" + accountType + ", status=" + status
				+ ", pinFailCnt=" + pinFailCnt + ", createdAt=" + createdAt + "]";
	}
}