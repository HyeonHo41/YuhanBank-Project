package bank.savings.dto;

// 현호작성
public enum ProductStatus {

	ACTIVE("진행 중"),
	COMPLETED("만기"),
	CANCELLED("중도 해지");

	private final String label;

	private ProductStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}