package bank.inquiry.dto;

// 현호작성
public enum InquiryStatus {

	WAITING("답변 대기"),
	ANSWERED("답변 완료");

	private final String label;

	private InquiryStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}
