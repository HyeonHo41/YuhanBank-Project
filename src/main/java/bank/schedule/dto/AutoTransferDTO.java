package bank.schedule.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 현호작성
public class AutoTransferDTO {

	private long autoTransferId;
	private long fromAccountId;
	private long toAccountId;
	private BigDecimal amount;
	private TransferCycle transferCycle;   // DAILY / WEEKLY / MONTHLY
	private LocalDateTime nextRunAt;
	private LocalDateTime lastRunAt;
	private LocalDate endDate;
	private AutoStatus status;   // ACTIVE / STOPPED
	private LocalDateTime createdAt;

	// 화면용 (JOIN 해서 채움)
	private String fromNumber;
	private String toNumber;
	private int runCount;   // 실행된 횟수

	public AutoTransferDTO() {
	}

	// 진행 중인지 (해지 가능)
	public boolean isActive() {
		return status == AutoStatus.ACTIVE;
	}

	public long getAutoTransferId() {
		return autoTransferId;
	}

	public void setAutoTransferId(long autoTransferId) {
		this.autoTransferId = autoTransferId;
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

	public TransferCycle getTransferCycle() {
		return transferCycle;
	}

	public void setTransferCycle(TransferCycle transferCycle) {
		this.transferCycle = transferCycle;
	}

	public LocalDateTime getNextRunAt() {
		return nextRunAt;
	}

	public void setNextRunAt(LocalDateTime nextRunAt) {
		this.nextRunAt = nextRunAt;
	}

	public LocalDateTime getLastRunAt() {
		return lastRunAt;
	}

	public void setLastRunAt(LocalDateTime lastRunAt) {
		this.lastRunAt = lastRunAt;
	}

	public LocalDate getEndDate() {
		return endDate;
	}

	public void setEndDate(LocalDate endDate) {
		this.endDate = endDate;
	}

	public AutoStatus getStatus() {
		return status;
	}

	public void setStatus(AutoStatus status) {
		this.status = status;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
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

	public int getRunCount() {
		return runCount;
	}

	public void setRunCount(int runCount) {
		this.runCount = runCount;
	}
}