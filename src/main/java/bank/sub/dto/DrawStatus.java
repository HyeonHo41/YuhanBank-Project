package bank.sub.dto;

// 성현작성
public enum DrawStatus {

	WAITING("발표 대기"),     // 등록 후 발표 시각 전 (스케줄러에 걸려 있음)
	COMPLETED("발표 완료"),
	CANCELLED("취소");

	private final String label;

	private DrawStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}