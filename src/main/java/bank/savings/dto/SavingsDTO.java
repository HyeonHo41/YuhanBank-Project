package bank.savings.dto;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

import bank.common.scheduler.TimeConfig;

// 현호작성
public class SavingsDTO {

	private long savingsId;
	private long accountId;
	private String savingsName;
	private BigDecimal monthlyPayment;
	private BigDecimal interestRate;   // 연 이율 %
	private LocalDateTime startDate;
	private LocalDateTime maturityDate;
	private LocalDateTime nextPaymentAt;
	private ProductStatus status;   // ACTIVE / COMPLETED / CANCELLED

	// 화면용 (JOIN·집계해서 채움)
	private String accountNumber;
	private int paidCount;   // 납입 횟수
	private BigDecimal paidTotal;   // 납입 원금 합계
	private BigDecimal interestPaid;   // 받은 이자

	public SavingsDTO() {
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

	public long getSavingsId() {
		return savingsId;
	}

	public void setSavingsId(long savingsId) {
		this.savingsId = savingsId;
	}

	public long getAccountId() {
		return accountId;
	}

	public void setAccountId(long accountId) {
		this.accountId = accountId;
	}

	public String getSavingsName() {
		return savingsName;
	}

	public void setSavingsName(String savingsName) {
		this.savingsName = savingsName;
	}

	public BigDecimal getMonthlyPayment() {
		return monthlyPayment;
	}

	public void setMonthlyPayment(BigDecimal monthlyPayment) {
		this.monthlyPayment = monthlyPayment;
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

	public LocalDateTime getNextPaymentAt() {
		return nextPaymentAt;
	}

	public void setNextPaymentAt(LocalDateTime nextPaymentAt) {
		this.nextPaymentAt = nextPaymentAt;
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

	public int getPaidCount() {
		return paidCount;
	}

	public void setPaidCount(int paidCount) {
		this.paidCount = paidCount;
	}

	public BigDecimal getPaidTotal() {
		return paidTotal;
	}

	public void setPaidTotal(BigDecimal paidTotal) {
		this.paidTotal = paidTotal;
	}

	public BigDecimal getInterestPaid() {
		return interestPaid;
	}

	public void setInterestPaid(BigDecimal interestPaid) {
		this.interestPaid = interestPaid;
	}
}