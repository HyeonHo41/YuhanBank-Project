package bank.admin.dto;

import java.math.BigDecimal;

// 현호작성
// 관리자 메인 요약 숫자
public class AdminSummaryDTO {

	private int members;   // 일반 회원 수 (탈퇴 제외)
	private int blocked;   // 잠김·정지 회원 수
	private int accounts;   // 해지 안 된 계좌 수
	private BigDecimal deposits;   // 원화 총 예치금
	private int suspicious;   // 확인 안 한 이상 거래
	private int inquiries;   // 답변 대기 문의
	private int todayTx;   // 오늘 거래 건수
	private int loanWait;   // 심사 대기 대출
	private int sessions;   // 접속 중인 세션

	public AdminSummaryDTO() {
	}

	public int getMembers() {
		return members;
	}

	public void setMembers(int members) {
		this.members = members;
	}

	public int getBlocked() {
		return blocked;
	}

	public void setBlocked(int blocked) {
		this.blocked = blocked;
	}

	public int getAccounts() {
		return accounts;
	}

	public void setAccounts(int accounts) {
		this.accounts = accounts;
	}

	public BigDecimal getDeposits() {
		return deposits;
	}

	public void setDeposits(BigDecimal deposits) {
		this.deposits = deposits;
	}

	public int getSuspicious() {
		return suspicious;
	}

	public void setSuspicious(int suspicious) {
		this.suspicious = suspicious;
	}

	public int getInquiries() {
		return inquiries;
	}

	public void setInquiries(int inquiries) {
		this.inquiries = inquiries;
	}

	public int getTodayTx() {
		return todayTx;
	}

	public void setTodayTx(int todayTx) {
		this.todayTx = todayTx;
	}

	public int getLoanWait() {
		return loanWait;
	}

	public void setLoanWait(int loanWait) {
		this.loanWait = loanWait;
	}

	public int getSessions() {
		return sessions;
	}

	public void setSessions(int sessions) {
		this.sessions = sessions;
	}
}
