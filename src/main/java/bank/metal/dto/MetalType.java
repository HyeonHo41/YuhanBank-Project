package bank.metal.dto;

import java.math.BigDecimal;

// 성현작성
public enum MetalType {

	// 기준 시세 (1g당 원) -> DB에 시세가 하나도 없을 때 데몬이 처음 넣는 값 + 시세가 벗어날 수 있는 범위의 기준
	GOLD("금", "190000.00"),    // [추가] 기준 시세
	SILVER("은", "2500.00");

	private final String label;
	private final BigDecimal basePrice;
	
	private MetalType(String label, String basePrice) {
		this.label = label;
		this.basePrice = new BigDecimal(basePrice);
	}

	public String getLabel() {
		return label;
	}
	
	public BigDecimal getBasePrice() {
		return basePrice;
	}
}