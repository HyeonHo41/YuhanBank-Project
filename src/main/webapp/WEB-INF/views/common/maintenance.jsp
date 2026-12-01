<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%--
	은행 점검 안내 (현호작성) - 점검 중에 돈이 움직이는 POST 요청이 오면 MaintenanceFilter 가 이 화면을 보여 줌 (상태 503)
	점검 안내 문구는 header.jspf 의 maintBanner 와 같은 값
--%>
<% request.setAttribute("pageTitle", "은행 점검 중"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>

<div class="inner auth-wrap">
	<div class="auth-card">
		<h1 class="auth-title">지금은 은행 점검 중입니다</h1>
		<p class="auth-desc">점검 시간에는 입금·출금·이체 등 거래를 할 수 없어요. 요청하신 거래는 처리되지 않았습니다.</p>
<% if (maintBanner != null) { %>
		<p class="flash flash-error" role="alert"><%= h(maintBanner) %></p>
<% } %>
		<p class="form-help">조회 화면은 점검 중에도 이용할 수 있어요. 점검이 끝나면 다시 시도해 주세요.</p>
		<div class="form-actions">
			<a class="btn btn-primary" href="<%= ctx %>/main">메인으로</a>
			<a class="btn" href="<%= ctx %>/account/list">계좌 조회</a>
		</div>
	</div>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
