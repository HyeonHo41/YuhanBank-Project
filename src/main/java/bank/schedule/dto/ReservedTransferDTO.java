package bank.schedule.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 현호작성
public class ReservedTransferDTO {

	private long reserveId;
	private long fromAccountId;
	private long toAccountId;
	private BigDecimal amount;
	private LocalDateTime reserveDate;
	private ReserveStatus status;   // WAITING / COMPLETED / FAILED / CANCELLED
	private LocalDateTime createdAt;
	private LocalDateTime executedAt;
	private String failureReason;

	// 화면용 (JOIN 해서 채움)
	private String fromNumber;
	private String toNumber;

	public ReservedTransferDTO() {
	}

	// 아직 실행 전인지 (취소 가능)
	public boolean isWaiting() {
		return status == ReserveStatus.WAITING;
	}

	public long getReserveId() {
		return reserveId;
	}

	public void setReserveId(long reserveId) {
		this.reserveId = reserveId;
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

	public BigDecimal getAmount() {
		return amount;
	}

	public void setAmount(BigDecimal amount) {
		this.amount = amount;
	}

	public LocalDateTime getReserveDate() {
		return reserveDate;
	}

	public void setReserveDate(LocalDateTime reserveDate) {
		this.reserveDate = reserveDate;
	}

	public ReserveStatus getStatus() {
		return status;
	}

	public void setStatus(ReserveStatus status) {
		this.status = status;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getExecutedAt() {
		return executedAt;
	}

	public void setExecutedAt(LocalDateTime executedAt) {
		this.executedAt = executedAt;
	}

	public String getFailureReason() {
		return failureReason;
	}

	public void setFailureReason(String failureReason) {
		this.failureReason = failureReason;
	}

	public String getFromNumber() {
		return fromNumber;
	}

	public void setFromNumber(String fromNumber) {
		this.fromNumber = fromNumber;
	}

	public String getToNumber() {
		return toNumber;
	}

	public void setToNumber(String toNumber) {
		this.toNumber = toNumber;
	}
}