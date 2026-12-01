<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.math.BigDecimal, java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO, bank.account.dto.AccountStatus, bank.account.dto.TransactionDTO, bank.common.util.MoneyUtil" %>
<%--
	메인 (현호작성) - GET /main (MainController), 관리자는 컨트롤러가 /admin 으로 보냄
	컨트롤러가 넘기는 값 : accounts (내 계좌 목록), total (원화 잔액 합계), recent (최근 거래 5건),
	                      savingsCount, depositCount, cardCount (진행 중 상품 수), unread (안 읽은 알림 수)
--%>
<% request.setAttribute("pageTitle", "메인"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	@SuppressWarnings("unchecked")
	List<TransactionDTO> recent = (List<TransactionDTO>) request.getAttribute("recent");
	BigDecimal total = (BigDecimal) request.getAttribute("total");
	int savingsCount = (Integer) request.getAttribute("savingsCount");
	int depositCount = (Integer) request.getAttribute("depositCount");
	int cardCount = (Integer) request.getAttribute("cardCount");
	int unread = (Integer) request.getAttribute("unread");

	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title"><%= h(loginUser.getName()) %>님, 안녕하세요</h1>
		<p class="page-desc">오늘도 YuhanBank 를 이용해 주셔서 감사합니다.</p>
	</div>

	<%-- ① 요약 숫자 --%>
	<dl class="stat-tiles">
		<div class="stat-tile">
			<dt>원화 잔액 합계</dt>
			<dd class="money"><%= MoneyUtil.won(total) %></dd>
		</div>
		<div class="stat-tile">
			<dt>진행 중인 적금 · 예금</dt>
			<dd><a href="<%= ctx %>/savings"><%= savingsCount %> · <%= depositCount %></a></dd>
		</div>
		<div class="stat-tile">
			<dt>사용 중인 카드</dt>
			<dd><a href="<%= ctx %>/card"><%= cardCount %>장</a></dd>
		</div>
		<div class="stat-tile">
			<dt>안 읽은 알림</dt>
			<dd><a href="<%= ctx %>/notice"><%= unread %>건</a></dd>
		</div>
	</dl>

	<%-- ② 자주 쓰는 메뉴 --%>
	<nav class="quick-menu" aria-label="자주 쓰는 메뉴">
		<a class="btn btn-primary" href="<%= ctx %>/account/transfer">계좌이체</a>
		<a class="btn" href="<%= ctx %>/account/trade">입금·출금</a>
		<a class="btn" href="<%= ctx %>/account/history">거래내역</a>
		<a class="btn" href="<%= ctx %>/schedule">예약·자동이체</a>
		<a class="btn" href="<%= ctx %>/account/open">계좌 개설</a>
	</nav>

	<%-- ③ 내 계좌 --%>
	<section class="card" aria-labelledby="acc-title">
		<h2 id="acc-title" class="card-title">내 계좌</h2>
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
					<tr><th scope="col">계좌번호</th><th scope="col">종류</th><th scope="col">상태</th><th scope="col" class="num">잔액</th></tr>
				</thead>
				<tbody>
<%	for (AccountDTO a : accounts) { %>
					<tr<%= a.isClosed() ? " class=\"closed\"" : "" %>>
						<td><a href="<%= ctx %>/account/history?accountId=<%= a.getAccountId() %>"><%= h(a.getAccountNumber()) %></a></td>
						<td><%= a.getAccountType().getLabel() %></td>
						<td><span class="badge <%= a.isActive() ? "badge-ok" : (a.getStatus() == AccountStatus.LOCKED ? "badge-error" : "") %>"><%= a.getStatus().getLabel() %></span></td>
						<td class="num money"><%= MoneyUtil.won(a.getBalance()) %></td>
					</tr>
<%	} %>
				</tbody>
			</table>
		</div>
<% } %>
	</section>

	<%-- ④ 최근 거래 --%>
	<section class="card" aria-labelledby="tx-title">
		<h2 id="tx-title" class="card-title">최근 거래</h2>
<% if (recent.isEmpty()) { %>
		<p class="empty">아직 거래가 없어요.</p>
<% } else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">최근 거래 5건</caption>
				<thead>
					<tr><th scope="col">일시</th><th scope="col">계좌</th><th scope="col">구분</th><th scope="col">내용</th><th scope="col" class="num">금액</th><th scope="col" class="num">거래 후 잔액</th></tr>
				</thead>
				<tbody>
<%	for (TransactionDTO t : recent) {
		boolean income = t.getTransactionType().isIncome(); %>
					<tr>
						<td><%= t.getTransactionDate().format(timeFormat) %></td>
						<td><%= h(t.getAccountNumber()) %></td>
						<td><%= t.getTransactionType().getLabel() %></td>
						<td class="wrap"><%= h(t.getDescription()) %></td>
						<td class="num <%= income ? "plus" : "minus" %>"><%= income ? "+" : "-" %><%= MoneyUtil.won(t.getAmount()) %></td>
						<td class="num"><%= MoneyUtil.won(t.getBalanceAfter()) %></td>
					</tr>
<%	} %>
				</tbody>
			</table>
		</div>
		<p class="form-help" style="margin-top:12px"><a href="<%= ctx %>/account/history">거래내역 더 보기 →</a></p>
<% } %>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
