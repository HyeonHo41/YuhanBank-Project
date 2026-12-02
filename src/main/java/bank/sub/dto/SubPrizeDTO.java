package bank.sub.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
// 회차별 추첨 결과 (그 회차 응모 자격이 있던 청약 계좌 1개 = 이 행 1개, 당첨·낙첨 모두 기록)
public class SubPrizeDTO {

	private long subPrizeId;              // SUB_PRIZE_PK
	private long drawId;
	private String memberId;
	private long subAccountId;
	private BigDecimal winCondition;      // 그 회차의 당첨 자격 (누적 납입액 기준)
	private boolean winner;               // IS_WINNER   Y 당첨 / N 낙첨
	private LocalDateTime prizeDate;      // 발표 시각

	// 화면용 (JOIN 해서 채움)
	private String drawName;              // 회차 이름
	private String subAccountNumber;      // 청약 계좌번호

	public SubPrizeDTO() {
	}

	public long getSubPrizeId() {
		return subPrizeId;
	}

	public void setSubPrizeId(long subPrizeId) {
		this.subPrizeId = subPrizeId;
	}

	public long getDrawId() {
		return drawId;
	}

	public void setDrawId(long drawId) {
		this.drawId = drawId;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public long getSubAccountId() {
		return subAccountId;
	}

	public void setSubAccountId(long subAccountId) {
		this.subAccountId = subAccountId;
	}

	public BigDecimal getWinCondition() {
		return winCondition;
	}

	public void setWinCondition(BigDecimal winCondition) {
		this.winCondition = winCondition;
	}

	public boolean isWinner() {
		return winner;
	}

	public void setWinner(boolean winner) {
		this.winner = winner;
	}

	public LocalDateTime getPrizeDate() {
		return prizeDate;
	}

	public void setPrizeDate(LocalDateTime prizeDate) {
		this.prizeDate = prizeDate;
	}

	public String getDrawName() {
		return drawName;
	}

	public void setDrawName(String drawName) {
		this.drawName = drawName;
	}

	public String getSubAccountNumber() {
		return subAccountNumber;
	}

	public void setSubAccountNumber(String subAccountNumber) {
		this.subAccountNumber = subAccountNumber;
	}

	@Override
	public String toString() {
		return "SubPrizeDTO [subPrizeId=" + subPrizeId + ", drawId=" + drawId + ", memberId=" + memberId
				+ ", subAccountId=" + subAccountId + ", winner=" + winner + ", prizeDate=" + prizeDate + "]";
	}
}