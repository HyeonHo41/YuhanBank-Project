<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.LocalDate, java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO, bank.account.dto.TransactionDTO, bank.common.util.MoneyUtil" %>
<%--
	거래내역 (현호작성) - GET /account/history?accountId=&from=&to= (AccountController)
	컨트롤러가 넘기는 값 : accounts (내 계좌 전체), selectedId (보고 있는 계좌), from·to (기간),
	                      histories (거래내역, 최신순), error (날짜 형식 오류·기간 거꾸로 등)
	계좌를 안 고르면 첫 번째 계좌, 기간을 비우면 최근 1개월
--%>
<% request.setAttribute("pageTitle", "거래내역"); request.setAttribute("menu", "account"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	@SuppressWarnings("unchecked")
	List<TransactionDTO> histories = (List<TransactionDTO>) request.getAttribute("histories");
	Long selectedId = (Long) request.getAttribute("selectedId");
	LocalDate from = (LocalDate) request.getAttribute("from");
	LocalDate to = (LocalDate) request.getAttribute("to");
	String error = (String) request.getAttribute("error");

	LocalDate today = LocalDate.now();
	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
	String idParam = (selectedId == null) ? "" : String.valueOf(selectedId);
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">거래내역</h1>
		<p class="page-desc">계좌와 기간을 골라 조회해요.</p>
	</div>

<% if (accounts.isEmpty()) { %>
	<div class="card empty">
		<p>계좌가 없어요.</p>
		<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
	</div>
<% } else { %>
	<%-- 조회 조건 (GET 이라 주소에 남아서 새로고침·뒤로가기 해도 같은 결과) --%>
	<section class="card">
		<form action="<%= ctx %>/account/history" method="get" class="form-inline filter-form">
			<div class="form-field">
				<label for="hi-account">계좌</label>
				<select id="hi-account" name="accountId">
<%	for (AccountDTO a : accounts) { %>
					<option value="<%= a.getAccountId() %>"<%= selectedId != null && selectedId == a.getAccountId() ? " selected" : "" %>><%= h(a.getAccountNumber()) %> (<%= a.getAccountType().getLabel() %><%= a.isClosed() ? ", 해지" : "" %>)</option>
<%	} %>
				</select>
			</div>
			<div class="form-field">
				<label for="hi-from">시작일</label>
				<input id="hi-from" type="date" name="from" value="<%= from == null ? "" : from %>" max="<%= today %>">
			</div>
			<div class="form-field">
				<label for="hi-to">종료일</label>
				<input id="hi-to" type="date" name="to" value="<%= to == null ? "" : to %>" max="<%= today %>">
			</div>
			<button type="submit" class="btn btn-primary">조회</button>
		</form>
		<p class="period-links">
			빠른 기간 :
			<a href="<%= ctx %>/account/history?accountId=<%= idParam %>&amp;from=<%= today %>&amp;to=<%= today %>">오늘</a>
			<a href="<%= ctx %>/account/history?accountId=<%= idParam %>&amp;from=<%= today.minusWeeks(1) %>&amp;to=<%= today %>">1주</a>
			<a href="<%= ctx %>/account/history?accountId=<%= idParam %>&amp;from=<%= today.minusMonths(1) %>&amp;to=<%= today %>">1개월</a>
			<a href="<%= ctx %>/account/history?accountId=<%= idParam %>&amp;from=<%= today.minusMonths(3) %>&amp;to=<%= today %>">3개월</a>
		</p>
	</section>

	<section class="card" aria-labelledby="hi-title">
		<h2 id="hi-title" class="card-title">조회 결과<%= histories == null ? "" : " " + histories.size() + "건" %></h2>
<%	if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} else if (histories == null || histories.isEmpty()) { %>
		<p class="empty">이 기간에는 거래가 없어요.</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">거래내역 (최신순)</caption>
				<thead>
					<tr>
						<th scope="col">일시</th><th scope="col">구분</th><th scope="col">내용</th><th scope="col">상대 계좌</th>
						<th scope="col" class="num">금액</th><th scope="col" class="num">거래 후 잔액</th>
					</tr>
				</thead>
				<tbody>
<%		for (TransactionDTO t : histories) {
			boolean income = t.getTransactionType().isIncome(); %>
					<tr>
						<td><%= t.getTransactionDate().format(timeFormat) %></td>
						<td><%= t.getTransactionType().getLabel() %></td>
						<td class="wrap"><%= h(t.getDescription()) %></td>
						<td><%= t.getRelatedAccountNumber() == null ? "-" : h(t.getRelatedAccountNumber()) %></td>
						<td class="num <%= income ? "plus" : "minus" %>"><%= income ? "+" : "-" %><%= MoneyUtil.won(t.getAmount()) %></td>
						<td class="num"><%= MoneyUtil.won(t.getBalanceAfter()) %></td>
					</tr>
<%		} %>
				</tbody>
			</table>
		</div>
<%	} %>
	</section>
<% } %>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
