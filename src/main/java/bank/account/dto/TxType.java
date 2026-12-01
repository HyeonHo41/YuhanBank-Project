package bank.account.dto;

// 현호작성
public enum TxType {

	// 기본 입출금
	DEPOSIT("입금", 1),
	WITHDRAW("출금", -1),
	TRANSFER_OUT("이체 출금", -1),
	TRANSFER_IN("이체 입금", 1),
	INTEREST("이자", 1),

	// 증여
	GIFT_OUT("증여 보냄", -1),
	GIFT_IN("증여 받음", 1),

	// 적금·예금
	SAVINGS_PAY("적금 납입", -1),
	SAVINGS_MATURITY("적금 지급", 1),
	TERM_DEPOSIT_OUT("예금 가입", -1),
	TERM_DEPOSIT_IN("예금 원금 지급", 1),

	// 대출
	LOAN_IN("대출금 입금", 1),
	LOAN_INTEREST("대출 이자", -1),
	LOAN_REPAY("대출 상환", -1),

	// 환전·금은·청약
	FX_BUY("외화 매수", -1),
	FX_SELL("외화 매도", 1),
	METAL_BUY("금·은 매수", -1),
	METAL_SELL("금·은 매도", 1),
	SUB_PAY("청약 납입", -1),
	SUB_DEPOSIT("청약 입금", 1);

	private final String label;
	private final int sign;

	private TxType(String label, int sign) {
		this.label = label;
		this.sign = sign;
	}

	public String getLabel() {
		return label;
	}

	public int getSign() {
		return sign;
	}

	// 들어오는 돈인지 (거래내역 + 표시)
	public boolean isIncome() {
		return sign > 0;
	}
}