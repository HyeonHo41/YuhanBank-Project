package bank.sub.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
// 청약 통장 (ACCOUNT_TYPE = 'SUBSCRIPTION' 인 계좌 1개 = 이 행 1개)
public class SubscriptionDTO {

	private long subAccountId;            // 청약 계좌 (ACCOUNT_ID)
	private Long autoPayAccountId;        // 자동 납입 출금 원화 계좌 (NULL 가능)
	private BigDecimal monthlyPayment;    // MAX_PAYMENT  월 납입액 (2만 ~ 50만 원)
	private boolean deleted;              // IS_DELETED   Y / N

	// 화면용 (JOIN 해서 채움)
	private String memberId;              // 청약 계좌 주인
	private String subAccountNumber;      // 청약 계좌번호
	private String autoPayAccountNumber;  // 자동 납입 계좌번호
	private BigDecimal balance;           // 청약 계좌 잔액 (납입금 + 이자)
	private LocalDateTime openedAt;       // 개설 시각 (자동 납입 회차 계산 기준)

	// 화면용 (납입 내역에서 계산해서 채움)
	private BigDecimal totalPaid;         // 누적 납입액 (당첨 자격 비교 기준)
	private int paidCount;                // 납입 횟수

	public SubscriptionDTO() {
	}

	public long getSubAccountId() {
		return subAccountId;
	}

	public void setSubAccountId(long subAccountId) {
		this.subAccountId = subAccountId;
	}

	public Long getAutoPayAccountId() {
		return autoPayAccountId;
	}

	public void setAutoPayAccountId(Long autoPayAccountId) {
		this.autoPayAccountId = autoPayAccountId;
	}

	public BigDecimal getMonthlyPayment() {
		return monthlyPayment;
	}

	public void setMonthlyPayment(BigDecimal monthlyPayment) {
		this.monthlyPayment = monthlyPayment;
	}

	public boolean isDeleted() {
		return deleted;
	}

	public void setDeleted(boolean deleted) {
		this.deleted = deleted;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public String getSubAccountNumber() {
		return subAccountNumber;
	}

	public void setSubAccountNumber(String subAccountNumber) {
		this.subAccountNumber = subAccountNumber;
	}

	public String getAutoPayAccountNumber() {
		return autoPayAccountNumber;
	}

	public void setAutoPayAccountNumber(String autoPayAccountNumber) {
		this.autoPayAccountNumber = autoPayAccountNumber;
	}

	public BigDecimal getBalance() {
		return balance;
	}

	public void setBalance(BigDecimal balance) {
		this.balance = balance;
	}

	public LocalDateTime getOpenedAt() {
		return openedAt;
	}

	public void setOpenedAt(LocalDateTime openedAt) {
		this.openedAt = openedAt;
	}

	public BigDecimal getTotalPaid() {
		return totalPaid;
	}

	public void setTotalPaid(BigDecimal totalPaid) {
		this.totalPaid = totalPaid;
	}

	public int getPaidCount() {
		return paidCount;
	}

	public void setPaidCount(int paidCount) {
		this.paidCount = paidCount;
	}

	@Override
	public String toString() {
		return "SubscriptionDTO [subAccountId=" + subAccountId + ", subAccountNumber=" + subAccountNumber
				+ ", memberId=" + memberId + ", monthlyPayment=" + monthlyPayment
				+ ", autoPayAccountId=" + autoPayAccountId + ", balance=" + balance
				+ ", totalPaid=" + totalPaid + ", paidCount=" + paidCount + ", deleted=" + deleted + "]";
	}
}