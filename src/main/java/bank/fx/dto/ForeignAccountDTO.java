package bank.fx.dto;

import java.math.BigDecimal;

// 성현작성
// 외화 계좌 잔액 (ACCOUNT_TYPE = 'FOREIGN' 인 계좌 1개 = 이 행 1개)
public class ForeignAccountDTO {

	private long accountId;
	private BigDecimal usd;
	private BigDecimal jpy;
	private BigDecimal cny;
	private BigDecimal eur;
	private boolean deleted;              // IS_DELETED   Y / N

	// 화면용 (JOIN 해서 채움)
	private String accountNumber;

	public ForeignAccountDTO() {
	}

	// 통화별 잔액
	public BigDecimal getAmount(Currency currency) {
		switch (currency) {
		case USD:
			return usd;
		case JPY:
			return jpy;
		case CNY:
			return cny;
		case EUR:
			return eur;
		default:
			return BigDecimal.ZERO;
		}
	}

	public long getAccountId() {
		return accountId;
	}

	public void setAccountId(long accountId) {
		this.accountId = accountId;
	}

	public BigDecimal getUsd() {
		return usd;
	}

	public void setUsd(BigDecimal usd) {
		this.usd = usd;
	}

	public BigDecimal getJpy() {
		return jpy;
	}

	public void setJpy(BigDecimal jpy) {
		this.jpy = jpy;
	}

	public BigDecimal getCny() {
		return cny;
	}

	public void setCny(BigDecimal cny) {
		this.cny = cny;
	}

	public BigDecimal getEur() {
		return eur;
	}

	public void setEur(BigDecimal eur) {
		this.eur = eur;
	}

	public boolean isDeleted() {
		return deleted;
	}

	public void setDeleted(boolean deleted) {
		this.deleted = deleted;
	}

	public String getAccountNumber() {
		return accountNumber;
	}

	public void setAccountNumber(String accountNumber) {
		this.accountNumber = accountNumber;
	}

	@Override
	public String toString() {
		return "ForeignAccountDTO [accountId=" + accountId + ", accountNumber=" + accountNumber
				+ ", usd=" + usd + ", jpy=" + jpy + ", cny=" + cny + ", eur=" + eur
				+ ", deleted=" + deleted + "]";
	}
}