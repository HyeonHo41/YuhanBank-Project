<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.math.BigDecimal, java.time.LocalDateTime, java.time.Duration, java.time.format.DateTimeFormatter,
		bank.account.dto.AccountDTO, bank.common.util.MoneyUtil, bank.common.scheduler.TimeConfig,
		bank.sub.dto.SubscriptionDTO, bank.sub.dto.SubPaymentDTO, bank.sub.dto.SubDrawDTO, bank.sub.dto.SubPrizeDTO,
		bank.sub.dto.DrawStatus, bank.sub.service.SubService" %>
<%--
	청약 (성현작성) - GET /sub (SubController)
	POST /sub/open (pin, pin2, monthly, autoPayAccountId, autoPayPin)     청약 통장 개설 (1인 1계좌)
	POST /sub/close (subAccountId, pin, refundAccountId)                  청약 해지 (잔액 전부 환급)
	컨트롤러가 넘기는 값 : subscription (내 청약 통장, 없으면 null), payments (납입 내역), draws (전체 회차),
	                      prizes (내 추첨 결과), accounts (원화 계좌), error, monthly·autoPayAccountId (개설 실패했을 때 입력값)
	자동 납입·이자는 납입 스케줄러가 1개월(시연 60초)마다, 당첨 발표는 회차의 발표 시각에 추첨 스레드가 처리
--%>
<% request.setAttribute("pageTitle", "청약"); request.setAttribute("menu", "sub"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	SubscriptionDTO sub = (SubscriptionDTO) request.getAttribute("subscription");
	@SuppressWarnings("unchecked")
	List<SubPaymentDTO> payments = (List<SubPaymentDTO>) request.getAttribute("payments");
	@SuppressWarnings("unchecked")
	List<SubDrawDTO> draws = (List<SubDrawDTO>) request.getAttribute("draws");
	@SuppressWarnings("unchecked")
	List<SubPrizeDTO> prizes = (List<SubPrizeDTO>) request.getAttribute("prizes");
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	String error = (String) request.getAttribute("error");

	// 개설 실패했을 때 다시 채울 값
	String monthly = (String) request.getAttribute("monthly");
	String pickedId = (String) request.getAttribute("autoPayAccountId");

	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");

	// 다음 자동 납입 예정 시각 (개설 시각 + (지난 개월 수 + 1) × 1개월, SubService.payMonthly 회차 계산과 같은 기준)
	LocalDateTime nextPayAt = null;
	if (sub != null) {
		long passed = Duration.between(sub.getOpenedAt(), LocalDateTime.now()).getSeconds() / TimeConfig.MONTH_SECONDS;
		nextPayAt = TimeConfig.plusMonths(sub.getOpenedAt(), passed + 1);
	}
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">청약</h1>
		<p class="page-desc">매달 정한 금액이 자동으로 납입되고 이자(연 <%= SubService.INTEREST_RATE.toPlainString() %>%)가 붙어요. 누적 납입액이 회차의 자격 이상이면 추첨 대상이 돼요.</p>
	</div>

<% if (error != null) { %>
	<p class="flash flash-error" role="alert"><%= h(error) %></p>
<% } %>

<% if (sub == null) { %>
	<%-- ① 청약 통장이 없으면 개설 폼 --%>
	<section class="card narrow" aria-labelledby="open-title">
		<h2 id="open-title" class="card-title">청약 통장 개설</h2>
<%	if (accounts.isEmpty()) { %>
		<div class="empty">
			<p>자동 납입에 쓸 원화 계좌가 없어요.</p>
			<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
		</div>
<%	} else { %>
		<ul class="form-help" style="margin-bottom:16px">
			<li>· 월 납입액 2만 ~ 50만 원 (만 원 단위) · 1인 1계좌</li>
			<li>· 개설 1개월(시연 60초) 뒤부터 매달 자동 납입 계좌에서 빠져나가요</li>
			<li>· 개설 뒤에는 납입액·자동 납입 계좌를 바꿀 수 없어요</li>
		</ul>
		<form action="<%= ctx %>/sub/open" method="post">
			<div class="form-row">
				<div class="form-field">
					<label for="sb-pin">청약 계좌 비밀번호 (숫자 4자리)</label>
					<input id="sb-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
				</div>
				<div class="form-field">
					<label for="sb-pin2">비밀번호 확인</label>
					<input id="sb-pin2" type="password" name="pin2" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
				</div>
			</div>
			<div class="form-field">
				<label for="sb-monthly">월 납입액 (원)</label>
				<input id="sb-monthly" type="text" name="monthly" value="<%= h(monthly) %>" required inputmode="numeric" placeholder="예) 100,000" autocomplete="off">
			</div>
			<div class="form-row">
				<div class="form-field">
					<label for="sb-auto">자동 납입 계좌</label>
					<select id="sb-auto" name="autoPayAccountId" required>
<%		for (AccountDTO a : accounts) {
			String id = String.valueOf(a.getAccountId()); %>
						<option value="<%= id %>"<%= id.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> · 잔액 <%= MoneyUtil.won(a.getBalance()) %></option>
<%		} %>
					</select>
				</div>
				<div class="form-field">
					<label for="sb-auto-pin">자동 납입 계좌 비밀번호</label>
					<input id="sb-auto-pin" type="password" name="autoPayPin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
				</div>
			</div>
			<button type="submit" class="btn btn-primary btn-block">청약 통장 만들기</button>
		</form>
<%	} %>
	</section>
<% } else { %>
	<%-- ① 내 청약 통장 --%>
	<section class="card" aria-labelledby="my-title">
		<h2 id="my-title" class="card-title">내 청약 통장 <span class="form-help"><%= h(sub.getSubAccountNumber()) %></span></h2>
		<dl class="stat-tiles">
			<div class="stat-tile">
				<dt>잔액 (납입금 + 이자)</dt>
				<dd class="money"><%= MoneyUtil.won(sub.getBalance()) %></dd>
			</div>
			<div class="stat-tile">
				<dt>누적 납입액 (추첨 자격 기준)</dt>
				<dd class="money"><%= MoneyUtil.won(sub.getTotalPaid()) %> <small><%= sub.getPaidCount() %>회</small></dd>
			</div>
			<div class="stat-tile">
				<dt>월 납입액</dt>
				<dd class="money"><%= MoneyUtil.won(sub.getMonthlyPayment()) %></dd>
			</div>
			<div class="stat-tile">
				<dt>다음 자동 납입</dt>
				<dd><%= nextPayAt.format(timeFormat) %> <small><%= h(sub.getAutoPayAccountNumber()) %></small></dd>
			</div>
		</dl>
		<div style="margin-top:16px">
			<details class="inline-details">
				<summary class="btn btn-sm">청약 해지</summary>
				<form action="<%= ctx %>/sub/close" method="post" class="form-inline"
					onsubmit="return confirm('청약 통장을 해지할까요? 잔액 <%= MoneyUtil.won(sub.getBalance()) %>이 고른 계좌로 환급되고, 누적 납입액은 사라져요.');">
					<input type="hidden" name="subAccountId" value="<%= sub.getSubAccountId() %>">
					<label class="sr-only" for="close-refund">환급받을 계좌</label>
					<select id="close-refund" name="refundAccountId" required>
<%		for (AccountDTO a : accounts) { %>
						<option value="<%= a.getAccountId() %>"><%= h(a.getAccountNumber()) %></option>
<%		} %>
					</select>
					<label class="sr-only" for="close-pin">청약 계좌 비밀번호</label>
					<input id="close-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" placeholder="비밀번호" autocomplete="off">
					<button type="submit" class="btn btn-sm btn-danger">해지</button>
				</form>
			</details>
		</div>
	</section>

	<%-- ② 납입 내역 --%>
	<section class="card" aria-labelledby="pay-title">
		<h2 id="pay-title" class="card-title">납입 내역 <%= payments.size() %>회</h2>
<%	if (payments.isEmpty()) { %>
		<p class="empty">아직 납입한 내역이 없어요. (첫 납입은 개설 1개월 뒤)</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">청약 납입 내역 (최신순)</caption>
				<thead>
					<tr><th scope="col">납입 시각</th><th scope="col" class="num">납입액</th></tr>
				</thead>
				<tbody>
<%		for (SubPaymentDTO p : payments) { %>
					<tr>
						<td><%= p.getPaymentDate().format(timeFormat) %></td>
						<td class="num money plus">+<%= MoneyUtil.won(p.getPaymentAmount()) %></td>
					</tr>
<%		} %>
				</tbody>
			</table>
		</div>
<%	} %>
	</section>
<% } %>

	<%-- ③ 청약 회차 (발표 예정 · 발표 완료) --%>
	<section class="card" aria-labelledby="draw-title">
		<h2 id="draw-title" class="card-title">청약 회차 <%= draws.size() %>건</h2>
<% if (draws.isEmpty()) { %>
		<p class="empty">등록된 회차가 없어요.</p>
<% } else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">청약 회차 목록 (최신순)</caption>
				<thead>
					<tr><th scope="col">회차</th><th scope="col">발표 시각</th><th scope="col" class="num">자격 (누적 납입액)</th>
						<th scope="col" class="num">당첨자 수</th><th scope="col">상태</th><th scope="col">내 자격</th></tr>
				</thead>
				<tbody>
<%	for (SubDrawDTO d : draws) {
		String badge = d.getStatus() == DrawStatus.WAITING ? "badge-warn"
				: d.getStatus() == DrawStatus.COMPLETED ? "badge-ok" : ""; %>
					<tr<%= d.getStatus() == DrawStatus.CANCELLED ? " class=\"closed\"" : "" %>>
						<td><%= h(d.getDrawName()) %></td>
						<td><%= d.getDrawDate().format(timeFormat) %></td>
						<td class="num"><%= MoneyUtil.won(d.getMinPaid()) %></td>
						<td class="num"><%= d.getWinnerCount() %>명</td>
						<td><span class="badge <%= badge %>"><%= d.getStatus().getLabel() %></span></td>
						<td>
<%		if (!d.isWaiting()) { %>
							-
<%		} else if (sub == null) { %>
							<span class="form-help">청약 통장 없음</span>
<%		} else if (sub.getTotalPaid().compareTo(d.getMinPaid()) >= 0) { %>
							<span class="badge badge-info">추첨 대상</span>
<%		} else { %>
							<span class="form-help"><%= MoneyUtil.won(d.getMinPaid().subtract(sub.getTotalPaid())) %> 더 필요</span>
<%		} %>
						</td>
					</tr>
<%	} %>
				</tbody>
			</table>
		</div>
<% } %>
	</section>

	<%-- ④ 내 추첨 결과 --%>
	<section class="card" aria-labelledby="prize-title">
		<h2 id="prize-title" class="card-title">내 추첨 결과 <%= prizes.size() %>건</h2>
<% if (prizes.isEmpty()) { %>
		<p class="empty">아직 추첨 결과가 없어요.</p>
<% } else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">내 추첨 결과 (최신 회차순)</caption>
				<thead>
					<tr><th scope="col">회차</th><th scope="col">발표 시각</th><th scope="col">청약 계좌</th><th scope="col">결과</th></tr>
				</thead>
				<tbody>
<%	for (SubPrizeDTO r : prizes) { %>
					<tr>
						<td><%= h(r.getDrawName()) %></td>
						<td><%= r.getPrizeDate() == null ? "-" : r.getPrizeDate().format(timeFormat) %></td>
						<td><%= h(r.getSubAccountNumber()) %></td>
						<td><span class="badge <%= r.isWinner() ? "badge-ok" : "" %>"><%= r.isWinner() ? "당첨" : "낙첨" %></span></td>
					</tr>
<%	} %>
				</tbody>
			</table>
		</div>
<% } %>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>