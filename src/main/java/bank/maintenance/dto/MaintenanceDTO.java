package bank.maintenance.dto;

import java.time.LocalDateTime;

// 현호작성
public class MaintenanceDTO {

	private long maintenanceId;
	private LocalDateTime startTime;
	private LocalDateTime endTime;
	private MaintenanceStatus status;   // SCHEDULED / RUNNING / COMPLETED
	private String description;

	public MaintenanceDTO() {
	}

	public long getMaintenanceId() {
		return maintenanceId;
	}

	public void setMaintenanceId(long maintenanceId) {
		this.maintenanceId = maintenanceId;
	}

	public LocalDateTime getStartTime() {
		return startTime;
	}

	public void setStartTime(LocalDateTime startTime) {
		this.startTime = startTime;
	}

	public LocalDateTime getEndTime() {
		return endTime;
	}

	public void setEndTime(LocalDateTime endTime) {
		this.endTime = endTime;
	}

	public MaintenanceStatus getStatus() {
		return status;
	}

	public void setStatus(MaintenanceStatus status) {
		this.status = status;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}
}
