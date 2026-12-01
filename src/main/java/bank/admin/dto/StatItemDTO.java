package bank.admin.dto;

import java.math.BigDecimal;

// 현호작성
// 통계 막대그래프 한 줄
public class StatItemDTO {

	private String key;   // DB 값 (CHECKING, DEPOSIT, 12-02 ...)
	private String label;   // 화면 표시 이름
	private int count;
	private BigDecimal amount;

	public StatItemDTO() {
	}

	public String getKey() {
		return key;
	}

	public void setKey(String key) {
		this.key = key;
	}

	public String getLabel() {
		return label;
	}

	public void setLabel(String label) {
		this.label = label;
	}

	public int getCount() {
		return count;
	}

	public void setCount(int count) {
		this.count = count;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public void setAmount(BigDecimal amount) {
		this.amount = amount;
	}
}
