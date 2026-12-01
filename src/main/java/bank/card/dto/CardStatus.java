package bank.card.dto;

// 현호작성
public enum CardStatus {

	ACTIVE("정상"),
	LOCKED("분실 정지"),
	CLOSED("해지");

	private final String label;

	private CardStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}