package bank.security.dto;

// 현호작성
public enum DetectType {

	LARGE_WITHDRAW("고액 반복 출금"),
	LARGE_GIFT("고액 증여"),
	OTHER("기타");

	private final String label;

	private DetectType(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}
