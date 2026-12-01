<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.math.BigDecimal, java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO, bank.account.dto.AccountStatus, bank.common.util.MoneyUtil" %>
<%--
	계좌 조회 (현호작성) - GET /account/list (AccountController)
	컨트롤러가 넘기는 값 : accounts (내 계좌 전체, 해지 계좌는 아래쪽), total (원화 잔액 합계)
	해지 : POST /account/close (accountId, pin) -> 결과는 flash 로 이 화면에 나옴
--%>
<% request.setAttribute("pageTitle", "계좌 조회"); request.setAttribute("menu", "account"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	BigDecimal total = (BigDecimal) request.getAttribute("total");
	DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">계좌 조회</h1>
		<p class="page-desc">원화 잔액 합계 <strong class="money"><%= MoneyUtil.won(total) %></strong> (해지 계좌·외화·청약 통장 제외)</p>
	</div>

	<div class="quick-menu">
		<a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 개설</a>
		<a class="btn" href="<%= ctx %>/account/trade">입금·출금</a>
		<a class="btn" href="<%= ctx %>/account/transfer">계좌이체</a>
	</div>

	<section class="card" aria-labelledby="list-title">
		<h2 id="list-title" class="card-title">내 계좌 <%= accounts.size() %>개</h2>
<% if (accounts.isEmpty()) { %>
		<div class="empty">
			<p>아직 계좌가 없어요.</p>
			<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">첫 계좌 만들기</a></p>
		</div>
<% } else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">내 계좌 목록</caption>
				<thead>
					<tr>
						<th scope="col">계좌번호</th><th scope="col">종류</th><th scope="col">상태</th>
						<th scope="col" class="num">잔액</th><th scope="col">개설일</th><th scope="col">관리</th>
					</tr>
				</thead>
				<tbody>
<%	for (AccountDTO a : accounts) { %>
					<tr<%= a.isClosed() ? " class=\"closed\"" : "" %>>
						<td><%= h(a.getAccountNumber()) %></td>
						<td><%= a.getAccountType().getLabel() %></td>
						<td>
							<span class="badge <%= a.isActive() ? "badge-ok" : (a.getStatus() == AccountStatus.LOCKED ? "badge-error" : "") %>"><%= a.getStatus().getLabel() %></span>
<%		if (a.getStatus() == AccountStatus.LOCKED) { %>
							<span class="form-help">비밀번호 5회 오류 · 고객센터 문의</span>
<%		} %>
						</td>
						<td class="num money"><%= MoneyUtil.won(a.getBalance()) %></td>
						<td><%= a.getCreatedAt() == null ? "-" : a.getCreatedAt().format(dateFormat) %></td>
						<td>
							<a class="btn btn-sm" href="<%= ctx %>/account/history?accountId=<%= a.getAccountId() %>">거래내역</a>
<%		if (!a.isClosed() && a.isWonAccount()) { %>
							<%-- 해지 : 펼치면 계좌 비밀번호를 받는 작은 폼 (잔액 0원·연결 상품 없음일 때만 서비스가 통과시킴) --%>
							<details class="inline-details">
								<summary class="btn btn-sm">해지</summary>
								<form action="<%= ctx %>/account/close" method="post" class="form-inline"
									onsubmit="return confirm('<%= h(a.getAccountNumber()) %> 계좌를 해지할까요? 연결된 카드도 함께 해지돼요.');">
									<input type="hidden" name="accountId" value="<%= a.getAccountId() %>">
									<label class="sr-only" for="close-pin-<%= a.getAccountId() %>">계좌 비밀번호</label>
									<input id="close-pin-<%= a.getAccountId() %>" type="password" name="pin" required inputmode="numeric"
										pattern="\d{4}" maxlength="4" placeholder="비밀번호 4자리" autocomplete="off">
									<button type="submit" class="btn btn-sm btn-danger">해지하기</button>
								</form>
							</details>
<%		} %>
						</td>
					</tr>
<%	} %>
				</tbody>
			</table>
		</div>
		<p class="form-help" style="margin-top:12px">해지는 잔액이 0원이고 연결된 적금·예금·자동이체·대출이 없을 때만 할 수 있어요.</p>
<% } %>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
