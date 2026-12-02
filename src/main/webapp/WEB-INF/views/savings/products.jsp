<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.math.BigDecimal, java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO, bank.common.util.MoneyUtil, bank.common.scheduler.TimeConfig,
		bank.savings.dto.SavingsDTO, bank.savings.dto.TermDepositDTO, bank.savings.dto.ProductStatus" %>
<%--
	예금·적금 (현호작성) - GET /savings?tab=savings|deposit (SavingsController)
	POST /savings/join (accountId, pin, name, monthly, months)     적금 가입 (1회차 바로 납입)
	POST /savings/cancel (savingsId)                                적금 중도 해지 (원금만)
	POST /savings/deposit-open (accountId, pin, principal, months)  정기예금 가입 (원금 한 번에 출금)
	POST /savings/deposit-cancel (depositId)                        정기예금 중도 해지 (원금 반환)
	컨트롤러가 넘기는 값 : tab, accounts (원화 계좌), savingsList, deposits, savingsRate, depositRate,
	                      error, accountId·name·monthly·principal·months (가입 실패했을 때 입력값)
	자동 납입·이자·만기는 스케줄러가 처리 (시연용 1개월 = TimeConfig.MONTH_SECONDS 초)
--%>
<% request.setAttribute("pageTitle", "예금·적금"); request.setAttribute("menu", "savings"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	@SuppressWarnings("unchecked")
	List<SavingsDTO> savingsList = (List<SavingsDTO>) request.getAttribute("savingsList");
	@SuppressWarnings("unchecked")
	List<TermDepositDTO> deposits = (List<TermDepositDTO>) request.getAttribute("deposits");
	BigDecimal savingsRate = (BigDecimal) request.getAttribute("savingsRate");
	BigDecimal depositRate = (BigDecimal) request.getAttribute("depositRate");
	boolean savingsTab = !"deposit".equals(request.getAttribute("tab"));
	String error = (String) request.getAttribute("error");

	// 가입 실패했을 때 다시 채울 값
	String pickedId = (String) request.getAttribute("accountId");
	String name = (String) request.getAttribute("name");
	String monthly = (String) request.getAttribute("monthly");
	String principal = (String) request.getAttribute("principal");
	String months = (String) request.getAttribute("months");
	if (months == null) months = "3";

	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
	String[] monthOptions = {"3", "6", "12"};
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">예금·적금</h1>
		<p class="page-desc">적금 연 <%= savingsRate %>% · 정기예금 연 <%= depositRate %>% (단리) · 시연용으로 1개월을 <%= TimeConfig.MONTH_SECONDS %>초로 줄였어요.</p>
	</div>

	<nav class="tabs" aria-label="적금 · 정기예금 선택">
		<a href="<%= ctx %>/savings?tab=savings"<%= savingsTab ? " class=\"on\" aria-current=\"page\"" : "" %>>적금</a>
		<a href="<%= ctx %>/savings?tab=deposit"<%= savingsTab ? "" : " class=\"on\" aria-current=\"page\"" %>>정기예금</a>
	</nav>

<% if (accounts.isEmpty()) { %>
	<div class="card empty">
		<p>가입에 쓸 계좌가 없어요.</p>
		<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
	</div>
<% } else { %>
	<%-- ① 가입 폼 --%>
	<section class="card narrow" aria-labelledby="join-title">
		<h2 id="join-title" class="card-title"><%= savingsTab ? "적금 가입" : "정기예금 가입" %></h2>
		<p class="form-help" style="margin:-8px 0 16px">
			<%= savingsTab ? "매월 정한 금액이 자동으로 빠져나가고, 만기에 낸 원금과 이자를 돌려받아요. 1회차는 가입할 때 바로 납입해요."
						   : "원금을 한 번에 맡기고 매월 이자를 받아요. 만기에 원금을 돌려받아요." %>
		</p>
<%	if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} %>
		<form action="<%= ctx %>/savings/<%= savingsTab ? "join" : "deposit-open" %>" method="post">
			<div class="form-field">
				<label for="sv-account">출금 계좌</label>
				<select id="sv-account" name="accountId" required>
<%	for (AccountDTO a : accounts) {
		String id = String.valueOf(a.getAccountId()); %>
					<option value="<%= id %>"<%= id.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> · 잔액 <%= MoneyUtil.won(a.getBalance()) %></option>
<%	} %>
				</select>
			</div>

<%	if (savingsTab) { %>
			<div class="form-field">
				<label for="sv-name">적금 이름 (선택)</label>
				<input id="sv-name" type="text" name="name" value="<%= h(name) %>" maxlength="16" placeholder="예) 여행 적금">
			</div>
<%	} %>

			<div class="form-row">
				<div class="form-field">
<%	if (savingsTab) { %>
					<label for="sv-amount">월 납입액 (원)</label>
					<input id="sv-amount" type="text" name="monthly" value="<%= h(monthly) %>" required inputmode="numeric" placeholder="1만 ~ 100만원">
<%	} else { %>
					<label for="sv-amount">맡길 원금 (원)</label>
					<input id="sv-amount" type="text" name="principal" value="<%= h(principal) %>" required inputmode="numeric" placeholder="10만원 이상">
<%	} %>
				</div>
				<div class="form-field">
					<label for="sv-months">기간</label>
					<select id="sv-months" name="months" required>
<%	for (String m : monthOptions) { %>
						<option value="<%= m %>"<%= m.equals(months) ? " selected" : "" %>><%= m %>개월 (시연 <%= Integer.parseInt(m) * TimeConfig.MONTH_SECONDS %>초)</option>
<%	} %>
					</select>
				</div>
			</div>

			<div class="form-field">
				<label for="sv-pin">계좌 비밀번호</label>
				<input id="sv-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
			</div>
			<button type="submit" class="btn btn-primary btn-block"><%= savingsTab ? "적금 가입" : "예금 가입" %></button>
		</form>
	</section>
<% } %>

	<%-- ② 목록 --%>
<% if (savingsTab) { %>
	<section class="card" aria-labelledby="sv-list-title">
		<h2 id="sv-list-title" class="card-title">내 적금 <%= savingsList.size() %>개</h2>
<%	if (savingsList.isEmpty()) { %>
		<p class="empty">가입한 적금이 없어요.</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">적금 목록 (진행 중 먼저)</caption>
				<thead>
					<tr><th scope="col">이름</th><th scope="col">출금 계좌</th><th scope="col" class="num">월 납입</th><th scope="col">납입</th>
						<th scope="col" class="num">납입 원금</th><th scope="col" class="num">받은 이자</th><th scope="col">다음 납입</th><th scope="col">만기</th><th scope="col">상태</th><th scope="col">관리</th></tr>
				</thead>
				<tbody>
<%		for (SavingsDTO s : savingsList) { %>
					<tr<%= s.isActive() ? "" : " class=\"closed\"" %>>
						<td><%= h(s.getSavingsName()) %></td>
						<td><%= h(s.getAccountNumber()) %></td>
						<td class="num"><%= MoneyUtil.won(s.getMonthlyPayment()) %></td>
						<td><%= s.getPaidCount() %> / <%= s.getMonths() %>회</td>
						<td class="num money"><%= MoneyUtil.won(s.getPaidTotal()) %></td>
						<td class="num"><%= MoneyUtil.won(s.getInterestPaid()) %></td>
						<td><%= s.getNextPaymentAt() == null ? "-" : s.getNextPaymentAt().format(timeFormat) %></td>
						<td><%= s.getMaturityDate().format(timeFormat) %></td>
						<td><span class="badge <%= s.isActive() ? "badge-ok" : (s.getStatus() == ProductStatus.COMPLETED ? "badge-info" : "") %>"><%= s.getStatus().getLabel() %></span></td>
						<td>
<%			if (s.isActive()) { %>
							<form action="<%= ctx %>/savings/cancel" method="post" onsubmit="return confirm('중도 해지하면 낸 원금만 돌려받고 이자는 없어요. 해지할까요?');">
								<input type="hidden" name="savingsId" value="<%= s.getSavingsId() %>">
								<button type="submit" class="btn btn-sm">중도 해지</button>
							</form>
<%			} else { %>
							-
<%			} %>
						</td>
					</tr>
<%		} %>
				</tbody>
			</table>
		</div>
<%	} %>
	</section>
<% } else { %>
	<section class="card" aria-labelledby="dp-list-title">
		<h2 id="dp-list-title" class="card-title">내 정기예금 <%= deposits.size() %>개</h2>
<%	if (deposits.isEmpty()) { %>
		<p class="empty">가입한 정기예금이 없어요.</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">정기예금 목록 (진행 중 먼저)</caption>
				<thead>
					<tr><th scope="col">계좌</th><th scope="col" class="num">원금</th><th scope="col">기간</th><th scope="col">이자</th>
						<th scope="col" class="num">받은 이자</th><th scope="col">가입</th><th scope="col">만기</th><th scope="col">상태</th><th scope="col">관리</th></tr>
				</thead>
				<tbody>
<%		for (TermDepositDTO d : deposits) { %>
					<tr<%= d.isActive() ? "" : " class=\"closed\"" %>>
						<td><%= h(d.getAccountNumber()) %></td>
						<td class="num money"><%= MoneyUtil.won(d.getPrincipal()) %></td>
						<td><%= d.getMonths() %>개월</td>
						<td><%= d.getInterestCount() %> / <%= d.getMonths() %>회</td>
						<td class="num"><%= MoneyUtil.won(d.getInterestPaid()) %></td>
						<td><%= d.getStartDate().format(timeFormat) %></td>
						<td><%= d.getMaturityDate().format(timeFormat) %></td>
						<td><span class="badge <%= d.isActive() ? "badge-ok" : (d.getStatus() == ProductStatus.COMPLETED ? "badge-info" : "") %>"><%= d.getStatus().getLabel() %></span></td>
						<td>
<%			if (d.isActive()) { %>
							<form action="<%= ctx %>/savings/deposit-cancel" method="post" onsubmit="return confirm('중도 해지하면 원금을 돌려받아요(이미 받은 이자는 그대로). 해지할까요?');">
								<input type="hidden" name="depositId" value="<%= d.getDepositId() %>">
								<button type="submit" class="btn btn-sm">중도 해지</button>
							</form>
<%			} else { %>
							-
<%			} %>
						</td>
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
