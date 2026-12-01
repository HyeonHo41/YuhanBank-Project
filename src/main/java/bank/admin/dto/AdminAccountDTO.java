package bank.admin.dto;

import bank.account.dto.AccountDTO;

// 현호작성
// 관리자 계좌 목록 한 줄 (계좌 정보 + 주인 이름)
public class AdminAccountDTO extends AccountDTO {

	private String memberName;

	public AdminAccountDTO() {
	}

	public String getMemberName() {
		return memberName;
	}

	public void setMemberName(String memberName) {
		this.memberName = memberName;
	}
}
