package bank.fx.dto;

// 성현작성
public enum ExchangeType {

	BUY("외화 사기"),     // 원화 계좌 출금 -> 외화 계좌 입금
	SELL("외화 팔기");    // 외화 계좌 출금 -> 원화 계좌 입금

	private final String label;

	private ExchangeType(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}