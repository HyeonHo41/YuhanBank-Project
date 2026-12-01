package bank.account.dto;

// 현호작성
public enum AccountType {

	CHECKING("입출금"),
	SAVINGS("저축"),
	FOREIGN("외화"),
	SUBSCRIPTION("청약");

	private final String label;

	private AccountType(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}

	// 원화 입출금, 증여 사용 가능한 계좌 체크
	public boolean isWon() {
		return this == CHECKING || this == SAVINGS;
	}
}
