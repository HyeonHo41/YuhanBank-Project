package bank.maintenance.dto;

import java.time.LocalDateTime;

// 은행 점검 정보 전달 객체.
public class MaintenanceDTO {
    private long maintenanceId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String status;
    private String description;

    public MaintenanceDTO() { }

    public MaintenanceDTO(long maintenanceId, LocalDateTime startTime, LocalDateTime endTime, String status, String description) {
        this.maintenanceId = maintenanceId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.description = description;
    }

    public long getMaintenanceId() {
        return maintenanceId;
    }

    public void setMaintenanceId(long maintenanceId) {
        this.maintenanceId = maintenanceId;
    }

    public long maintenanceId() {
        return maintenanceId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime startTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public LocalDateTime endTime() {
        return endTime;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String status() {
        return status;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
