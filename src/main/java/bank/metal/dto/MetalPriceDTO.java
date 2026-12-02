package bank.metal.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
public class MetalPriceDTO {

	private long metalPriceId;            // METAL_PRICE_PK
	private MetalType metalType;          // GOLD / SILVER
	private BigDecimal pricePerGram;      // 1g당 원
	private LocalDateTime updatedAt;

	// 화면용 (직전 시세, 전광판 ▲▼ 표시)
	private BigDecimal prevPrice;

	public MetalPriceDTO() {
	}

	// 직전 대비 변동폭 (직전 값이 없으면 0)
	public BigDecimal getChange() {
		if (prevPrice == null || pricePerGram == null) return BigDecimal.ZERO;
		return pricePerGram.subtract(prevPrice);
	}

	// 올랐는지
	public boolean isUp() {
		return getChange().signum() > 0;
	}

	// 내렸는지
	public boolean isDown() {
		return getChange().signum() < 0;
	}

	public long getMetalPriceId() {
		return metalPriceId;
	}

	public void setMetalPriceId(long metalPriceId) {
		this.metalPriceId = metalPriceId;
	}

	public MetalType getMetalType() {
		return metalType;
	}

	public void setMetalType(MetalType metalType) {
		this.metalType = metalType;
	}

	public BigDecimal getPricePerGram() {
		return pricePerGram;
	}

	public void setPricePerGram(BigDecimal pricePerGram) {
		this.pricePerGram = pricePerGram;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public BigDecimal getPrevPrice() {
		return prevPrice;
	}

	public void setPrevPrice(BigDecimal prevPrice) {
		this.prevPrice = prevPrice;
	}

	@Override
	public String toString() {
		return "MetalPriceDTO [metalPriceId=" + metalPriceId + ", metalType=" + metalType
				+ ", pricePerGram=" + pricePerGram + ", prevPrice=" + prevPrice
				+ ", updatedAt=" + updatedAt + "]";
	}
}