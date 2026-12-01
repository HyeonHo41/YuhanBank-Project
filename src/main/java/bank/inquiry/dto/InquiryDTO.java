package bank.inquiry.dto;

import java.time.LocalDateTime;

// 현호작성
public class InquiryDTO {

	private long inquiryId;
	private String memberId;
	private String title;
	private String content;
	private String answer;
	private String answeredBy;
	private InquiryStatus status;   // WAITING / ANSWERED
	private LocalDateTime createdAt;
	private LocalDateTime answeredAt;

	// 화면용 (JOIN 해서 채움)
	private String memberName;

	public InquiryDTO() {
	}

	// 답변이 달렸는지
	public boolean isAnswered() {
		return status == InquiryStatus.ANSWERED;
	}

	public long getInquiryId() {
		return inquiryId;
	}

	public void setInquiryId(long inquiryId) {
		this.inquiryId = inquiryId;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public String getAnswer() {
		return answer;
	}

	public void setAnswer(String answer) {
		this.answer = answer;
	}

	public String getAnsweredBy() {
		return answeredBy;
	}

	public void setAnsweredBy(String answeredBy) {
		this.answeredBy = answeredBy;
	}

	public InquiryStatus getStatus() {
		return status;
	}

	public void setStatus(InquiryStatus status) {
		this.status = status;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getAnsweredAt() {
		return answeredAt;
	}

	public void setAnsweredAt(LocalDateTime answeredAt) {
		this.answeredAt = answeredAt;
	}

	public String getMemberName() {
		return memberName;
	}

	public void setMemberName(String memberName) {
		this.memberName = memberName;
	}
}
