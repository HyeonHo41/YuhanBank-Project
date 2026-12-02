package bank.fx.dto;

import java.math.BigDecimal;

// 성현작성
public enum Currency {

	USD("미국 달러", "$", "1380.0000"),   // 기준 환율
	JPY("일본 엔", "¥", "9.2000"),
	CNY("중국 위안", "元", "190.0000"),
	EUR("유럽 유로", "€", "1500.0000");

	private final String label;
	private final String symbol;   // 화면 금액 앞에 붙이는 기호
	private final BigDecimal baseRate;  

	private Currency(String label, String symbol, String baseRate) {
		this.label = label;
		this.symbol = symbol;
		this.baseRate = new BigDecimal(baseRate); 
	}

	public String getLabel() {
		return label;
	}

	public String getSymbol() {
		return symbol;
	}
	
	public BigDecimal getBaseRate() {
		return baseRate;
	}
}