package bank.fx.dto;

// 성현작성
public enum ExchangeStatus {

	PROCESSING("처리 중"),   // 신청 직후 (처리 지연 스레드가 도는 동안)
	COMPLETED("완료"),
	FAILED("실패");

	private final String label;

	private ExchangeStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}