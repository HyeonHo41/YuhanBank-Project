package bank.account.dto;

// 현호작성
public enum AccountStatus {

	ACTIVE("정상"),
	LOCKED("잠김"),      
	CLOSED("해지");

	private final String label;

	private AccountStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}