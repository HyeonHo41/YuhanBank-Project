package bank.savings.dto;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

import bank.common.scheduler.TimeConfig;

// 현호작성
public class TermDepositDTO {

	private long depositId;
	private long accountId;
	private BigDecimal principal;
	private BigDecimal interestRate;   // 연 이율 %
	private LocalDateTime startDate;
	private LocalDateTime maturityDate;
	private ProductStatus status;   // ACTIVE / COMPLETED / CANCELLED

	// 화면용 (JOIN·집계해서 채움)
	private String accountNumber;
	private int interestCount;   // 이자 받은 횟수
	private BigDecimal interestPaid;   // 받은 이자 합계

	public TermDepositDTO() {
	}

	// 가입 기간(개월) -> 시연용 달력이라 DB에 개월 수가 없어서 시작~만기 시간으로 계산
	public int getMonths() {
		if (startDate == null || maturityDate == null) return 0;
		long seconds = Duration.between(startDate, maturityDate).getSeconds();
		return (int) Math.max(1, Math.round((double) seconds / TimeConfig.MONTH_SECONDS));
	}

	// 진행 중인지 (해지 가능)
	public boolean isActive() {
		return status == ProductStatus.ACTIVE;
	}

	public long getDepositId() {
		return depositId;
	}

	public void setDepositId(long depositId) {
		this.depositId = depositId;
	}

	public long getAccountId() {
		return accountId;
	}

	public void setAccountId(long accountId) {
		this.accountId = accountId;
	}

	public BigDecimal getPrincipal() {
		return principal;
	}

	public void setPrincipal(BigDecimal principal) {
		this.principal = principal;
	}

	public BigDecimal getInterestRate() {
		return interestRate;
	}

	public void setInterestRate(BigDecimal interestRate) {
		this.interestRate = interestRate;
	}

	public LocalDateTime getStartDate() {
		return startDate;
	}

	public void setStartDate(LocalDateTime startDate) {
		this.startDate = startDate;
	}

	public LocalDateTime getMaturityDate() {
		return maturityDate;
	}

	public void setMaturityDate(LocalDateTime maturityDate) {
		this.maturityDate = maturityDate;
	}

	public ProductStatus getStatus() {
		return status;
	}

	public void setStatus(ProductStatus status) {
		this.status = status;
	}

	public String getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(String accountNumber) {
		this.accountNumber = accountNumber;
	}

	public int getInterestCount() {
		return interestCount;
	}

	public void setInterestCount(int interestCount) {
		this.interestCount = interestCount;
	}

	public BigDecimal getInterestPaid() {
		return interestPaid;
	}

	public void setInterestPaid(BigDecimal interestPaid) {
		this.interestPaid = interestPaid;
	}
}