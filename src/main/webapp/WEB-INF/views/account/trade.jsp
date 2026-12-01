<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, bank.account.dto.AccountDTO, bank.common.util.MoneyUtil" %>
<%--
	입금·출금 (현호작성) - GET /account/trade?tab=deposit|withdraw (AccountController)
	POST /account/deposit (accountId, amount), POST /account/withdraw (accountId, pin, amount)
	컨트롤러가 넘기는 값 : tab, accounts (거래 가능한 원화 계좌), error (실패 메시지)
	실패하면 같은 요청을 forward 해서 request.getParameter 로 고른 계좌·금액을 다시 채운다 (비밀번호 제외)
--%>
<% request.setAttribute("pageTitle", "입금·출금"); request.setAttribute("menu", "account"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	String tab = (String) request.getAttribute("tab");
	boolean deposit = !"withdraw".equals(tab);
	String error = (String) request.getAttribute("error");

	String pickedId = request.getParameter("accountId");
	String amount = request.getParameter("amount");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">입금·출금</h1>
		<p class="page-desc">창구에서 현금을 넣고 빼는 것처럼 내 계좌에 입금·출금해요.</p>
	</div>

	<nav class="tabs" aria-label="입금 · 출금 선택">
		<a href="<%= ctx %>/account/trade?tab=deposit"<%= deposit ? " class=\"on\" aria-current=\"page\"" : "" %>>입금</a>
		<a href="<%= ctx %>/account/trade?tab=withdraw"<%= deposit ? "" : " class=\"on\" aria-current=\"page\"" %>>출금</a>
	</nav>

<% if (accounts.isEmpty()) { %>
	<div class="card empty">
		<p>거래할 수 있는 계좌가 없어요.</p>
		<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
	</div>
<% } else { %>
	<section class="card narrow">
<%	if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} %>
		<form action="<%= ctx %>/account/<%= deposit ? "deposit" : "withdraw" %>" method="post">
			<div class="form-field">
				<label for="trade-account"><%= deposit ? "입금할" : "출금할" %> 계좌</label>
				<select id="trade-account" name="accountId" required>
<%	for (AccountDTO a : accounts) {
		String id = String.valueOf(a.getAccountId()); %>
					<option value="<%= id %>"<%= id.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> (<%= a.getAccountType().getLabel() %>) · 잔액 <%= MoneyUtil.won(a.getBalance()) %></option>
<%	} %>
				</select>
			</div>

			<div class="form-field">
				<label for="trade-amount">금액 (원)</label>
				<input id="trade-amount" type="text" name="amount" value="<%= h(amount) %>" required inputmode="numeric" placeholder="예) 50,000" autocomplete="off">
			</div>

<%	if (!deposit) { %>
			<div class="form-field">
				<label for="trade-pin">계좌 비밀번호</label>
				<input id="trade-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off" aria-describedby="trade-pin-help">
				<p id="trade-pin-help" class="form-help">숫자 4자리 · 5번 틀리면 계좌가 잠겨요</p>
			</div>
<%	} %>

			<button type="submit" class="btn btn-primary btn-block"><%= deposit ? "입금하기" : "출금하기" %></button>
		</form>
	</section>
<% } %>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
