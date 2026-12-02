package bank.sub.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
// 당첨 발표 회차 (관리자가 등록 -> 발표 시각에 스케줄러가 추첨)
public class SubDrawDTO {

	private long drawId;
	private String drawName;              // 회차 이름 (예: 2026년 12월 유한아파트)
	private LocalDateTime drawDate;       // 발표 시각
	private BigDecimal minPaid;           // 당첨 자격 (누적 납입액 이상)
	private int winnerCount;              // 당첨자 수
	private DrawStatus status;            // WAITING / COMPLETED / CANCELLED
	private LocalDateTime createdAt;

	public SubDrawDTO() {
	}

	// 발표 전인지 (취소 가능)
	public boolean isWaiting() {
		return status == DrawStatus.WAITING;
	}

	public long getDrawId() {
		return drawId;
	}

	public void setDrawId(long drawId) {
		this.drawId = drawId;
	}

	public String getDrawName() {
		return drawName;
	}

	public void setDrawName(String drawName) {
		this.drawName = drawName;
	}

	public LocalDateTime getDrawDate() {
		return drawDate;
	}

	public void setDrawDate(LocalDateTime drawDate) {
		this.drawDate = drawDate;
	}

	public BigDecimal getMinPaid() {
		return minPaid;
	}

	public void setMinPaid(BigDecimal minPaid) {
		this.minPaid = minPaid;
	}

	public int getWinnerCount() {
		return winnerCount;
	}

	public void setWinnerCount(int winnerCount) {
		this.winnerCount = winnerCount;
	}

	public DrawStatus getStatus() {
		return status;
	}

	public void setStatus(DrawStatus status) {
		this.status = status;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	@Override
	public String toString() {
		return "SubDrawDTO [drawId=" + drawId + ", drawName=" + drawName + ", drawDate=" + drawDate
				+ ", minPaid=" + minPaid + ", winnerCount=" + winnerCount + ", status=" + status + "]";
	}
}