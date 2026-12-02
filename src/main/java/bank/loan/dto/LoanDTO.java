package bank.loan.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
public class LoanDTO {

	private long loanId;
	private String memberId;
	private BigDecimal interestRate;        // 연 이율 % (3.50 = 3.5%)
	private BigDecimal originalAmount;      // LOAN_ORIGINAL_AMOUNT  최초 대출금 (신청액)
	private BigDecimal remainingAmount;     // 남은 원금
	private long accountId;                 // 대출금이 들어가고 이자가 빠지는 원화 계좌
	private int loanMonths;                 // 대출 기간 (개월)
	private LocalDateTime appliedAt;        // 신청 시각
	private LocalDateTime loanDate;         // 대출 실행 시각 (승인 후)
	private LocalDateTime dueDate;          // 최종 상환 시각
	private LocalDateTime nextInterestAt;   // 다음 이자 차감 시각
	private int overdueCount;               // 이자 연체 횟수
	private String rejectReason;
	private boolean deleted;                // IS_DELETED   Y / N
	private LoanStatus status;              // WAIT / APPROVE / REJECT / REPAID

	// 화면용 (JOIN 해서 채움)
	private String accountNumber;

	// 화면용 (심사 진행률 %, 심사 스레드가 메모리에 들고 있는 값 -> Service가 채움)
	private int progress;

	public LoanDTO() {
	}

	// 심사 중인지
	public boolean isWaiting() {
		return status == LoanStatus.WAIT;
	}

	// 상환 중인지 (승인되어 이자 차감·상환 가능)
	public boolean isApproved() {
		return status == LoanStatus.APPROVE;
	}

	// 연체 중인지 (상환 중 + 연체 횟수 1 이상)
	public boolean isOverdue() {
		return status == LoanStatus.APPROVE && overdueCount > 0;
	}

	// 지금까지 갚은 원금
	public BigDecimal getRepaidAmount() {
		if (originalAmount == null || remainingAmount == null) return BigDecimal.ZERO;
		return originalAmount.subtract(remainingAmount);
	}

	public long getLoanId() {
		return loanId;
	}

	public void setLoanId(long loanId) {
		this.loanId = loanId;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public BigDecimal getInterestRate() {
		return interestRate;
	}

	public void setInterestRate(BigDecimal interestRate) {
		this.interestRate = interestRate;
	}

	public BigDecimal getOriginalAmount() {
		return originalAmount;
	}

	public void setOriginalAmount(BigDecimal originalAmount) {
		this.originalAmount = originalAmount;
	}

	public BigDecimal getRemainingAmount() {
		return remainingAmount;
	}

	public void setRemainingAmount(BigDecimal remainingAmount) {
		this.remainingAmount = remainingAmount;
	}

	public long getAccountId() {
		return accountId;
	}

	public void setAccountId(long accountId) {
		this.accountId = accountId;
	}

	public int getLoanMonths() {
		return loanMonths;
	}

	public void setLoanMonths(int loanMonths) {
		this.loanMonths = loanMonths;
	}

	public LocalDateTime getAppliedAt() {
		return appliedAt;
	}

	public void setAppliedAt(LocalDateTime appliedAt) {
		this.appliedAt = appliedAt;
	}

	public LocalDateTime getLoanDate() {
		return loanDate;
	}

	public void setLoanDate(LocalDateTime loanDate) {
		this.loanDate = loanDate;
	}

	public LocalDateTime getDueDate() {
		return dueDate;
	}

	public void setDueDate(LocalDateTime dueDate) {
		this.dueDate = dueDate;
	}

	public LocalDateTime getNextInterestAt() {
		return nextInterestAt;
	}

	public void setNextInterestAt(LocalDateTime nextInterestAt) {
		this.nextInterestAt = nextInterestAt;
	}

	public int getOverdueCount() {
		return overdueCount;
	}

	public void setOverdueCount(int overdueCount) {
		this.overdueCount = overdueCount;
	}

	public String getRejectReason() {
		return rejectReason;
	}

	public void setRejectReason(String rejectReason) {
		this.rejectReason = rejectReason;
	}

	public boolean isDeleted() {
		return deleted;
	}

	public void setDeleted(boolean deleted) {
		this.deleted = deleted;
	}

	public LoanStatus getStatus() {
		return status;
	}

	public void setStatus(LoanStatus status) {
		this.status = status;
	}

	public String getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(String accountNumber) {
		this.accountNumber = accountNumber;
	}

	public int getProgress() {
		return progress;
	}

	public void setProgress(int progress) {
		this.progress = progress;
	}

	@Override
	public String toString() {
		return "LoanDTO [loanId=" + loanId + ", memberId=" + memberId + ", status=" + status
				+ ", originalAmount=" + originalAmount + ", remainingAmount=" + remainingAmount
				+ ", interestRate=" + interestRate + ", loanMonths=" + loanMonths
				+ ", overdueCount=" + overdueCount + ", nextInterestAt=" + nextInterestAt + "]";
	}
}