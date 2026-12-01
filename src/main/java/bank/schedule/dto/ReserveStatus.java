package bank.schedule.dto;

// 현호작성
public enum ReserveStatus {

	WAITING("대기"),
	COMPLETED("완료"),
	FAILED("실패"),
	CANCELLED("취소");

	private final String label;

	private ReserveStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}