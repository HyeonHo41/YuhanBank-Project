package bank.loan.dto;

// 성현작성
public enum LoanStatus {

	WAIT("심사 중"),        // 신청 직후 (심사 스레드가 진행률을 올리는 동안)
	APPROVE("상환 중"),     // 승인 -> 대출금 입금 완료, 이자 차감·상환 진행 중
	REJECT("거절"),
	REPAID("상환 완료");    // 남은 원금 0

	private final String label;

	private LoanStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}

	// 아직 끝나지 않은 대출인지 (계좌 해지·회원 탈퇴를 막는 상태)
	public boolean isOngoing() {
		return this == WAIT || this == APPROVE;
	}
}