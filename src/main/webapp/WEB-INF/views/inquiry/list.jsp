<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.format.DateTimeFormatter, bank.inquiry.dto.InquiryDTO" %>
<%--
	1:1 문의 (현호작성) - GET /inquiry 내 문의 목록 + 작성 폼, POST /inquiry/write (title, content) (InquiryController)
	컨트롤러가 넘기는 값 : list (내 문의, 최신순), error·title·content (작성 실패했을 때)
	답변은 관리자 화면(/admin/inquiries)에서 달고, 달리면 알림이 옴
--%>
<% request.setAttribute("pageTitle", "1:1 문의"); request.setAttribute("menu", "inquiry"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<InquiryDTO> list = (List<InquiryDTO>) request.getAttribute("list");
	String error = (String) request.getAttribute("error");
	String title = (String) request.getAttribute("title");
	String content = (String) request.getAttribute("content");
	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">1:1 문의</h1>
		<p class="page-desc">궁금한 점을 남겨 주세요. 답변이 달리면 알림으로 알려 드려요.</p>
	</div>

	<%-- ① 문의 작성 --%>
	<section class="card narrow" aria-labelledby="write-title">
		<h2 id="write-title" class="card-title">문의하기</h2>
<% if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<% } %>
		<form action="<%= ctx %>/inquiry/write" method="post">
			<div class="form-field">
				<label for="iq-title">제목</label>
				<input id="iq-title" type="text" name="title" value="<%= h(title) %>" required maxlength="100">
			</div>
			<div class="form-field">
				<label for="iq-content">내용</label>
				<textarea id="iq-content" name="content" required maxlength="2000" aria-describedby="iq-content-help"><%= h(content) %></textarea>
				<p id="iq-content-help" class="form-help">2000자까지 · 계좌 비밀번호 같은 개인 정보는 적지 마세요</p>
			</div>
			<button type="submit" class="btn btn-primary">문의 등록</button>
		</form>
	</section>

	<%-- ② 내 문의 --%>
	<section class="card" aria-labelledby="my-title">
		<h2 id="my-title" class="card-title">내 문의 <%= list.size() %>건</h2>
<% if (list.isEmpty()) { %>
		<p class="empty">아직 남긴 문의가 없어요.</p>
<% } else { %>
		<ul class="qa-list">
<%	for (InquiryDTO q : list) { %>
			<li class="qa-item">
				<details>
					<summary>
						<span class="badge <%= q.isAnswered() ? "badge-ok" : "badge-warn" %>"><%= q.getStatus().getLabel() %></span>
						<span class="qa-title"><%= h(q.getTitle()) %></span>
						<span class="qa-date"><%= q.getCreatedAt().format(timeFormat) %></span>
					</summary>
					<div class="qa-body">
						<p class="qa-question"><%= h(q.getContent()) %></p>
<%		if (q.isAnswered()) { %>
						<div class="qa-answer">
							<strong>답변</strong> <span class="qa-date"><%= q.getAnsweredAt().format(timeFormat) %></span>
							<p><%= h(q.getAnswer()) %></p>
						</div>
<%		} else { %>
						<p class="form-help">아직 답변을 기다리고 있어요.</p>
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
