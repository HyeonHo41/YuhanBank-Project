package bank.savings.dto;

// 현호작성
public enum SavingsHistoryType {

	PAYMENT("납입"),
	INTEREST("이자"),
	MATURITY("원금 지급");

	private final String label;

	private SavingsHistoryType(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}