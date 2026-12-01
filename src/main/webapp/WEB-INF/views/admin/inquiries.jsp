<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.format.DateTimeFormatter, bank.inquiry.dto.InquiryDTO" %>
<%--
	고객 문의 (현호작성) - GET /admin/inquiries (AdminController)
	POST /admin/inquiry-answer (inquiryId, answer) 답변 등록 -> 문의한 회원에게 알림
	컨트롤러가 넘기는 값 : list (InquiryDTO + 회원 이름, 답변 대기 먼저 · 최신순)
--%>
<% request.setAttribute("pageTitle", "고객 문의"); request.setAttribute("adminMenu", "inquiries"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/admin/adminNav.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<InquiryDTO> list = (List<InquiryDTO>) request.getAttribute("list");
	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	int waiting = 0;
	for (InquiryDTO q : list) {
		if (!q.isAnswered()) waiting++;
	}
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">고객 문의</h1>
		<p class="page-desc">전체 <%= list.size() %>건 · 답변 대기 <strong><%= waiting %></strong>건</p>
	</div>

	<section class="card">
<% if (list.isEmpty()) { %>
		<p class="empty">문의가 없어요.</p>
<% } else { %>
		<ul class="qa-list">
<%	for (InquiryDTO q : list) { %>
			<li class="qa-item">
				<details<%= q.isAnswered() ? "" : " open" %>>
					<summary>
						<span class="badge <%= q.isAnswered() ? "badge-ok" : "badge-warn" %>"><%= q.getStatus().getLabel() %></span>
						<span class="qa-title"><%= h(q.getTitle()) %></span>
						<span class="qa-date"><%= h(q.getMemberName()) %> (<%= h(q.getMemberId()) %>) · <%= q.getCreatedAt().format(timeFormat) %></span>
					</summary>
					<div class="qa-body">
						<p class="qa-question"><%= h(q.getContent()) %></p>
<%		if (q.isAnswered()) { %>
						<div class="qa-answer">
							<strong>답변</strong> <span class="qa-date"><%= h(q.getAnsweredBy()) %> · <%= q.getAnsweredAt().format(timeFormat) %></span>
							<p><%= h(q.getAnswer()) %></p>
						</div>
<%		} else { %>
						<form action="<%= ctx %>/admin/inquiry-answer" method="post" class="answer-form">
							<input type="hidden" name="inquiryId" value="<%= q.getInquiryId() %>">
							<div class="form-field">
								<label for="answer-<%= q.getInquiryId() %>">답변</label>
								<textarea id="answer-<%= q.getInquiryId() %>" name="answer" required maxlength="2000"></textarea>
							</div>
							<button type="submit" class="btn btn-primary btn-sm">답변 등록</button>
						</form>
<%		} %>
					</div>
				</details>
			</li>
<%	} %>
		</ul>
<% } %>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
