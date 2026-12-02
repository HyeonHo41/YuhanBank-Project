package bank.metal.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

// 성현작성
// 회원별 금·은 보유량 (회원 1명 + 종류 1개 = 이 행 1개)
public class MetalHoldingDTO {

	private String memberId;
	private MetalType metalType;          // GOLD / SILVER
	private BigDecimal metalAmount;       // 보유량 (g, 소수 4자리)

	public MetalHoldingDTO() {
	}

	// 현재 시세로 계산한 평가 금액 (원 미만 버림, 화면 표시용)
	public BigDecimal getValue(BigDecimal pricePerGram) {
		if (metalAmount == null || pricePerGram == null) return BigDecimal.ZERO;
		return metalAmount.multiply(pricePerGram).setScale(0, RoundingMode.DOWN);
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public MetalType getMetalType() {
		return metalType;
	}

	public void setMetalType(MetalType metalType) {
		this.metalType = metalType;
	}

	public BigDecimal getMetalAmount() {
		return metalAmount;
	}

	public void setMetalAmount(BigDecimal metalAmount) {
		this.metalAmount = metalAmount;
	}

	@Override
	public String toString() {
		return "MetalHoldingDTO [memberId=" + memberId + ", metalType=" + metalType
				+ ", metalAmount=" + metalAmount + "]";
	}
}