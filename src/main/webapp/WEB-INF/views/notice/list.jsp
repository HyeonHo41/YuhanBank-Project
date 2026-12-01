<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.format.DateTimeFormatter, bank.notice.dto.NotificationDTO" %>
<%--
	알림함 (현호작성) - GET /notice (NotificationController)
	알림을 누르면 GET /notice/go?id= -> 읽음 처리 후 연결된 화면으로 이동, POST /notice/read-all 모두 읽음
	컨트롤러가 넘기는 값 : list (최근 알림 100건, 최신순)
--%>
<% request.setAttribute("pageTitle", "알림함"); request.setAttribute("menu", "inquiry"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<NotificationDTO> list = (List<NotificationDTO>) request.getAttribute("list");
	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm");
%>

<div class="inner">
	<div class="page-head notice-head">
		<div>
			<h1 class="page-title">알림함</h1>
			<p class="page-desc">안 읽은 알림 <%= unreadCount %>건 · 최근 100건까지 보여요.</p>
		</div>
<% if (unreadCount > 0) { %>
		<form action="<%= ctx %>/notice/read-all" method="post">
			<button type="submit" class="btn btn-sm">모두 읽음</button>
		</form>
<% } %>
	</div>

	<section class="card" aria-label="알림 목록">
<% if (list.isEmpty()) { %>
		<p class="empty">받은 알림이 없어요.</p>
<% } else { %>
		<ul class="noti-list">
<%	for (NotificationDTO n : list) { %>
			<li class="noti-item<%= n.isRead() ? "" : " unread" %>">
				<a href="<%= ctx %>/notice/go?id=<%= n.getNotiId() %>">
					<span class="badge"><%= n.getNotiType().getLabel() %></span>
					<span class="noti-msg"><%= h(n.getMessage()) %></span>
					<span class="noti-date"><%= n.getCreatedAt().format(timeFormat) %><%= n.isRead() ? "" : "<span class=\"sr-only\"> (안 읽음)</span>" %></span>
				</a>
			</li>
<%	} %>
		</ul>
<% } %>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
