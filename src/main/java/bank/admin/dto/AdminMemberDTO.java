package bank.admin.dto;

import java.math.BigDecimal;

import bank.member.dto.MemberDTO;

// 현호작성
// 관리자 회원 목록 한 줄 (회원 정보 + 계좌 수·잔액 합계)
public class AdminMemberDTO extends MemberDTO {

	private int accountCount;   // 해지 안 된 계좌 수
	private BigDecimal totalBalance;   // 계좌 잔액 합계

	public AdminMemberDTO() {
	}

	public int getAccountCount() {
		return accountCount;
	}

	public void setAccountCount(int accountCount) {
		this.accountCount = accountCount;
	}

	public BigDecimal getTotalBalance() {
		return totalBalance;
	}

	public void setTotalBalance(BigDecimal totalBalance) {
		this.totalBalance = totalBalance;
	}
}
