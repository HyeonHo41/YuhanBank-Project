package bank.maintenance.dto;

// 현호작성
public enum MaintenanceStatus {

	SCHEDULED("예정"),
	RUNNING("점검 중"),
	COMPLETED("종료");

	private final String label;

	private MaintenanceStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}
