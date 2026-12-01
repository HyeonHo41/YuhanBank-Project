package bank.notice.dto;

// 현호작성
public enum NotiType {

	INFO("안내"),
	MONEY("입출금"),
	SECURITY("보안"),
	OTP("인증번호"),
	LOAN("대출"),
	FX("외환"),
	METAL("금·은"),
	SUB("청약"),
	ADMIN("관리자");

	private final String label;

	private NotiType(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}
