package bank.security.dto;

// 현호작성
public enum OtpPurpose {

	TRANSFER("계좌이체"),
	GIFT("증여"),
	WITHDRAW("회원탈퇴");

	private final String label;

	private OtpPurpose(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}
