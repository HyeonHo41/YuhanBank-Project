<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.format.DateTimeFormatter, bank.admin.dto.AdminAccountDTO, bank.account.dto.AccountStatus, bank.common.util.MoneyUtil" %>
<%--
	계좌 관리 (현호작성) - GET /admin/accounts (AdminController)
	POST /admin/account-unlock (accountId) 계좌 비밀번호 5회 오류 잠금 해제 -> 결과는 flash, 계좌 주인에게 알림
	컨트롤러가 넘기는 값 : list (AdminAccountDTO - 계좌 정보 + 주인 이름, 계좌 번호순)
--%>
<% request.setAttribute("pageTitle", "계좌 관리"); request.setAttribute("adminMenu", "accounts"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/admin/adminNav.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AdminAccountDTO> list = (List<AdminAccountDTO>) request.getAttribute("list");
	DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd");
	int locked = 0;
	for (AdminAccountDTO a : list) {
		if (a.getStatus() == AccountStatus.LOCKED) locked++;
	}
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">계좌 관리</h1>
		<p class="page-desc">전체 <%= list.size() %>개 · 잠긴 계좌 <strong><%= locked %></strong>개 (계좌 비밀번호를 5번 틀리면 잠겨요)</p>
	</div>

	<section class="card">
<% if (list.isEmpty()) { %>
		<p class="empty">계좌가 없어요.</p>
<% } else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">전체 계좌 목록</caption>
				<thead>
					<tr><th scope="col">계좌번호</th><th scope="col">주인</th><th scope="col">종류</th><th scope="col" class="num">잔액</th>
						<th scope="col">상태</th><th scope="col">비밀번호 오류</th><th scope="col">개설일</th><th scope="col">관리</th></tr>
				</thead>
				<tbody>
<%	for (AdminAccountDTO a : list) {
		boolean isLocked = a.getStatus() == AccountStatus.LOCKED; %>
					<tr<%= a.isClosed() ? " class=\"closed\"" : "" %>>
						<td><%= h(a.getAccountNumber()) %></td>
						<td><%= h(a.getMemberName()) %> <span class="form-help">(<%= h(a.getMemberId()) %>)</span></td>
						<td><%= a.getAccountType().getLabel() %></td>
						<td class="num"><%= MoneyUtil.won(a.getBalance()) %></td>
						<td><span class="badge <%= a.isActive() ? "badge-ok" : (isLocked ? "badge-error" : "") %>"><%= a.getStatus().getLabel() %></span></td>
						<td><%= a.getPinFailCnt() %>회</td>
						<td><%= a.getCreatedAt() == null ? "-" : a.getCreatedAt().format(dateFormat) %></td>
						<td>
<%		if (isLocked) { %>
							<form action="<%= ctx %>/admin/account-unlock" method="post" onsubmit="return confirm('<%= h(a.getAccountNumber()) %> 계좌 잠금을 풀까요?');">
								<input type="hidden" name="accountId" value="<%= a.getAccountId() %>">
								<button type="submit" class="btn btn-sm btn-primary">잠금 해제</button>
							</form>
<%		} else { %>
							-
<%		} %>
						</td>
					</tr>
<%	} %>
				</tbody>
			</table>
		</div>
<% } %>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
