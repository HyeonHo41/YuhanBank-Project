package bank.security.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 현호작성
public class SuspiciousLogDTO {

	private long logId;
	private String memberId;
	private long accountId;
	private DetectType detectType;   // LARGE_WITHDRAW / LARGE_GIFT / OTHER
	private String reason;
	private BigDecimal totalAmount;
	private LocalDateTime detectedAt;
	private boolean checked;   // CHECKED_YN (Y -> true)
	private String checkedBy;
	private LocalDateTime checkedAt;

	// 화면·감지용 (JOIN·집계해서 채움)
	private String accountNumber;
	private int txCount;   // 감지 구간 안의 거래 건수

	public SuspiciousLogDTO() {
	}

	public long getLogId() {
		return logId;
	}

	public void setLogId(long logId) {
		this.logId = logId;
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

	public DetectType getDetectType() {
		return detectType;
	}

	public void setDetectType(DetectType detectType) {
		this.detectType = detectType;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public void setTotalAmount(BigDecimal totalAmount) {
		this.totalAmount = totalAmount;
	}

	public LocalDateTime getDetectedAt() {
		return detectedAt;
	}

	public void setDetectedAt(LocalDateTime detectedAt) {
		this.detectedAt = detectedAt;
	}

	public boolean isChecked() {
		return checked;
	}

	public void setChecked(boolean checked) {
		this.checked = checked;
	}

	public String getCheckedBy() {
		return checkedBy;
	}

	public void setCheckedBy(String checkedBy) {
		this.checkedBy = checkedBy;
	}

	public LocalDateTime getCheckedAt() {
		return checkedAt;
	}

	public void setCheckedAt(LocalDateTime checkedAt) {
		this.checkedAt = checkedAt;
	}

	public String getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(String accountNumber) {
		this.accountNumber = accountNumber;
	}

	public int getTxCount() {
		return txCount;
	}

	public void setTxCount(int txCount) {
		this.txCount = txCount;
	}
}
