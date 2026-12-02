package bank.metal.dto;

// 성현작성
public enum MetalTradeType {

	BUY("매수"),     // 원화 계좌 출금 -> 보유량 증가
	SELL("매도");    // 보유량 감소 -> 원화 계좌 입금

	private final String label;

	private MetalTradeType(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}