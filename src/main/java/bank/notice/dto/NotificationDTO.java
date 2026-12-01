package bank.notice.dto;

import java.time.LocalDateTime;

// 현호작성
public class NotificationDTO {

	private long notiId;
	private String memberId;
	private NotiType notiType;   // INFO / MONEY / SECURITY / OTP / ...
	private String message;
	private String linkUrl;
	private boolean read;   // IS_READ (Y -> true)
	private LocalDateTime createdAt;

	public NotificationDTO() {
	}

	public long getNotiId() {
		return notiId;
	}

	public void setNotiId(long notiId) {
		this.notiId = notiId;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public NotiType getNotiType() {
		return notiType;
	}

	public void setNotiType(NotiType notiType) {
		this.notiType = notiType;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

	public String getLinkUrl() {
		return linkUrl;
	}

	public void setLinkUrl(String linkUrl) {
		this.linkUrl = linkUrl;
	}

	public boolean isRead() {
		return read;
	}

	public void setRead(boolean read) {
		this.read = read;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}
}
