package bank.schedule.dto;

// 현호작성
public enum AutoStatus {

	ACTIVE("진행 중"),
	STOPPED("해지");

	private final String label;

	private AutoStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}