<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" import="bank.admin.dto.AdminSummaryDTO, bank.common.util.MoneyUtil" %>
<%--
	관리자 요약 (현호작성) - GET /admin (AdminController, LoginFilter 가 관리자만 통과)
	컨트롤러가 넘기는 값 : summary (AdminSummaryDTO - 회원·계좌·예치금·이상 거래·문의·오늘 거래·대출 대기·접속 세션)
--%>
<% request.setAttribute("pageTitle", "관리자"); request.setAttribute("adminMenu", "home"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/admin/adminNav.jspf" %>
<%
	AdminSummaryDTO s = (AdminSummaryDTO) request.getAttribute("summary");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">관리자 요약</h1>
		<p class="page-desc">지금 은행 상태를 한눈에 봐요. 숫자를 누르면 해당 관리 화면으로 가요.</p>
	</div>

	<h2 class="card-title">처리할 일</h2>
	<dl class="stat-tiles">
		<div class="stat-tile<%= s.getSuspicious() > 0 ? " alert" : "" %>">
			<dt>확인 안 한 이상 거래</dt>
			<dd><a href="<%= ctx %>/admin/suspicious"><%= s.getSuspicious() %>건</a></dd>
		</div>
		<div class="stat-tile<%= s.getInquiries() > 0 ? " alert" : "" %>">
			<dt>답변 대기 문의</dt>
			<dd><a href="<%= ctx %>/admin/inquiries"><%= s.getInquiries() %>건</a></dd>
		</div>
		<div class="stat-tile">
			<dt>잠김·정지 회원</dt>
			<dd><a href="<%= ctx %>/admin/members"><%= s.getBlocked() %>명</a></dd>
		</div>
		<div class="stat-tile">
			<dt>심사 대기 대출</dt>
			<dd><%= s.getLoanWait() %>건</dd>
		</div>
	</dl>

	<h2 class="card-title" style="margin-top:28px">은행 현황</h2>
	<dl class="stat-tiles">
		<div class="stat-tile">
			<dt>회원 (탈퇴 제외)</dt>
			<dd><a href="<%= ctx %>/admin/members"><%= s.getMembers() %>명</a></dd>
		</div>
		<div class="stat-tile">
			<dt>계좌 (해지 제외)</dt>
			<dd><a href="<%= ctx %>/admin/accounts"><%= s.getAccounts() %>개</a></dd>
		</div>
		<div class="stat-tile">
			<dt>원화 총 예치금</dt>
			<dd class="money"><%= MoneyUtil.won(s.getDeposits()) %></dd>
		</div>
		<div class="stat-tile">
			<dt>오늘 거래</dt>
			<dd><a href="<%= ctx %>/admin/stats"><%= s.getTodayTx() %>건</a></dd>
		</div>
		<div class="stat-tile">
			<dt>접속 중인 세션</dt>
			<dd><%= s.getSessions() %>개</dd>
		</div>
	</dl>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
