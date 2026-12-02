package bank.sub.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
// 청약 납입 내역 (자동 납입 1회 = 이 행 1개)
public class SubPaymentDTO {

	private long subPaymentId;            // SUB_PAY_PK
	private String memberId;
	private long subAccountId;            // 청약 계좌
	private LocalDateTime paymentDate;    // 납입 시각
	private BigDecimal paymentAmount;     // 납입액

	public SubPaymentDTO() {
	}

	public long getSubPaymentId() {
		return subPaymentId;
	}

	public void setSubPaymentId(long subPaymentId) {
		this.subPaymentId = subPaymentId;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public long getSubAccountId() {
		return subAccountId;
	}

	public void setSubAccountId(long subAccountId) {
		this.subAccountId = subAccountId;
	}

	public LocalDateTime getPaymentDate() {
		return paymentDate;
	}

	public void setPaymentDate(LocalDateTime paymentDate) {
		this.paymentDate = paymentDate;
	}

	public BigDecimal getPaymentAmount() {
		return paymentAmount;
	}

	public void setPaymentAmount(BigDecimal paymentAmount) {
		this.paymentAmount = paymentAmount;
	}

	@Override
	public String toString() {
		return "SubPaymentDTO [subPaymentId=" + subPaymentId + ", memberId=" + memberId
				+ ", subAccountId=" + subAccountId + ", paymentDate=" + paymentDate
				+ ", paymentAmount=" + paymentAmount + "]";
	}
}