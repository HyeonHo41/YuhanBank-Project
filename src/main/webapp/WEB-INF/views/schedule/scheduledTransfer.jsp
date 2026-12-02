<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.LocalDate, java.time.LocalDateTime, java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO, bank.common.util.MoneyUtil,
		bank.schedule.dto.ReservedTransferDTO, bank.schedule.dto.ReserveStatus, bank.schedule.dto.AutoTransferDTO, bank.schedule.dto.TransferCycle" %>
<%--
	예약·자동이체 (현호작성) - GET /schedule?tab=reserve|auto (ScheduleController)
	POST /schedule/reserve (accountId, pin, toNumber, amount, reserveDate)   예약이체 등록
	POST /schedule/reserve-cancel (reserveId)                                  예약 취소
	POST /schedule/auto (accountId, pin, toNumber, amount, cycle, endDate)     자동이체 등록
	POST /schedule/auto-stop (autoId)                                          자동이체 해지
	컨트롤러가 넘기는 값 : tab, accounts (원화 계좌), reserves (예약 목록), autos (자동이체 목록),
	                      error, accountId·toNumber·amount·reserveDate·cycle·endDate (등록 실패했을 때 입력값)
	실제 이체는 스케줄러 스레드가 정한 시각에 한다 (예약 : schedule() 1회, 자동 : 몇 초마다 확인)
--%>
<% request.setAttribute("pageTitle", "예약·자동이체"); request.setAttribute("menu", "transfer"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	@SuppressWarnings("unchecked")
	List<ReservedTransferDTO> reserves = (List<ReservedTransferDTO>) request.getAttribute("reserves");
	@SuppressWarnings("unchecked")
	List<AutoTransferDTO> autos = (List<AutoTransferDTO>) request.getAttribute("autos");
	boolean reserveTab = !"auto".equals(request.getAttribute("tab"));
	String error = (String) request.getAttribute("error");

	// 등록 실패했을 때 다시 채울 값
	String pickedId = (String) request.getAttribute("accountId");
	String toNumber = (String) request.getAttribute("toNumber");
	String amount = (String) request.getAttribute("amount");
	String reserveDate = (String) request.getAttribute("reserveDate");
	String cycle = (String) request.getAttribute("cycle");
	String endDate = (String) request.getAttribute("endDate");

	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
	// datetime-local 의 최솟값 (시연용으로 초까지 고를 수 있게 step="1", 기본값은 1분 뒤)
	LocalDateTime now = LocalDateTime.now().withNano(0);
	String minReserve = now.toString();
	if (reserveDate == null) reserveDate = now.plusMinutes(1).toString();
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">예약·자동이체</h1>
		<p class="page-desc">정한 시각에 한 번(예약이체), 또는 주기마다 계속(자동이체) 보내요. 비밀번호는 등록할 때만 확인해요.</p>
	</div>

	<nav class="tabs" aria-label="예약이체 · 자동이체 선택">
		<a href="<%= ctx %>/schedule?tab=reserve"<%= reserveTab ? " class=\"on\" aria-current=\"page\"" : "" %>>예약이체</a>
		<a href="<%= ctx %>/schedule?tab=auto"<%= reserveTab ? "" : " class=\"on\" aria-current=\"page\"" %>>자동이체</a>
	</nav>

<% if (accounts.isEmpty()) { %>
	<div class="card empty">
		<p>보낼 수 있는 계좌가 없어요.</p>
		<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
	</div>
<% } else { %>
	<%-- ① 등록 폼 (탭에 따라 예약 / 자동) --%>
	<section class="card narrow" aria-labelledby="form-title">
		<h2 id="form-title" class="card-title"><%= reserveTab ? "예약이체 등록" : "자동이체 등록" %></h2>
<%	if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} %>
		<form action="<%= ctx %>/schedule/<%= reserveTab ? "reserve" : "auto" %>" method="post">
			<div class="form-field">
				<label for="sc-from">보내는 계좌</label>
				<select id="sc-from" name="accountId" required>
<%	for (AccountDTO a : accounts) {
		String id = String.valueOf(a.getAccountId()); %>
					<option value="<%= id %>"<%= id.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> · 잔액 <%= MoneyUtil.won(a.getBalance()) %></option>
<%	} %>
				</select>
			</div>
			<div class="form-row">
				<div class="form-field">
					<label for="sc-to">받는 계좌번호</label>
					<input id="sc-to" type="text" name="toNumber" value="<%= h(toNumber) %>" required placeholder="110-00000001" pattern="\d{3}-\d{8}" maxlength="12" autocomplete="off">
				</div>
				<div class="form-field">
					<label for="sc-amount">금액 (원)</label>
					<input id="sc-amount" type="text" name="amount" value="<%= h(amount) %>" required inputmode="numeric" placeholder="예) 50,000" autocomplete="off">
				</div>
			</div>

<%	if (reserveTab) { %>
			<div class="form-field">
				<label for="sc-when">보낼 시각</label>
				<input id="sc-when" type="datetime-local" name="reserveDate" value="<%= h(reserveDate) %>" required min="<%= minReserve %>" step="1" aria-describedby="sc-when-help">
				<p id="sc-when-help" class="form-help">지금부터 10초 이후 ~ 1년 이내 (그 시각이 되면 스케줄러가 자동으로 보내요)</p>
			</div>
<%	} else { %>
			<div class="form-row">
				<div class="form-field">
					<label for="sc-cycle">주기</label>
					<select id="sc-cycle" name="cycle" required aria-describedby="sc-cycle-help">
<%		for (TransferCycle c : TransferCycle.values()) { %>
						<option value="<%= c.name() %>"<%= c.name().equals(cycle) ? " selected" : "" %>><%= c.getLabel() %> (시연 <%= c.getSeconds() %>초)</option>
<%		} %>
					</select>
					<p id="sc-cycle-help" class="form-help">발표용으로 시간을 줄였어요. 첫 이체는 한 주기 뒤예요.</p>
				</div>
				<div class="form-field">
					<label for="sc-end">종료일 (선택)</label>
					<input id="sc-end" type="date" name="endDate" value="<%= h(endDate) %>" min="<%= LocalDate.now() %>">
					<p class="form-help">비워 두면 해지할 때까지 계속</p>
				</div>
			</div>
<%	} %>

			<div class="form-field">
				<label for="sc-pin">계좌 비밀번호</label>
				<input id="sc-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
			</div>
			<button type="submit" class="btn btn-primary btn-block"><%= reserveTab ? "예약하기" : "자동이체 등록" %></button>
		</form>
	</section>
<% } %>

	<%-- ② 목록 --%>
<% if (reserveTab) { %>
	<section class="card" aria-labelledby="rv-title">
		<h2 id="rv-title" class="card-title">내 예약이체 <%= reserves.size() %>건</h2>
<%	if (reserves.isEmpty()) { %>
		<p class="empty">예약한 이체가 없어요.</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">예약이체 목록 (최신순)</caption>
				<thead>
					<tr><th scope="col">보낼 시각</th><th scope="col">보내는 계좌</th><th scope="col">받는 계좌</th><th scope="col" class="num">금액</th><th scope="col">상태</th><th scope="col">관리</th></tr>
				</thead>
				<tbody>
<%		for (ReservedTransferDTO r : reserves) {
			String badge = r.getStatus() == ReserveStatus.COMPLETED ? "badge-ok"
					: r.getStatus() == ReserveStatus.FAILED ? "badge-error"
					: r.getStatus() == ReserveStatus.WAITING ? "badge-warn" : ""; %>
					<tr<%= r.getStatus() == ReserveStatus.CANCELLED ? " class=\"closed\"" : "" %>>
						<td><%= r.getReserveDate().format(timeFormat) %></td>
						<td><%= h(r.getFromNumber()) %></td>
						<td><%= h(r.getToNumber()) %></td>
						<td class="num money"><%= MoneyUtil.won(r.getAmount()) %></td>
						<td>
							<span class="badge <%= badge %>"><%= r.getStatus().getLabel() %></span>
<%			if (r.getFailureReason() != null) { %>
							<span class="form-help"><%= h(r.getFailureReason()) %></span>
<%			} %>
						</td>
						<td>
<%			if (r.isWaiting()) { %>
							<form action="<%= ctx %>/schedule/reserve-cancel" method="post" onsubmit="return confirm('이 예약을 취소할까요?');">
								<input type="hidden" name="reserveId" value="<%= r.getReserveId() %>">
								<button type="submit" class="btn btn-sm">취소</button>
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
	<section class="card" aria-labelledby="au-title">
		<h2 id="au-title" class="card-title">내 자동이체 <%= autos.size() %>건</h2>
<%	if (autos.isEmpty()) { %>
		<p class="empty">등록한 자동이체가 없어요.</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">자동이체 목록 (최신순)</caption>
				<thead>
					<tr><th scope="col">주기</th><th scope="col">보내는 계좌</th><th scope="col">받는 계좌</th><th scope="col" class="num">금액</th>
						<th scope="col">다음 이체</th><th scope="col">실행</th><th scope="col">종료일</th><th scope="col">상태</th><th scope="col">관리</th></tr>
				</thead>
				<tbody>
<%		for (AutoTransferDTO t : autos) { %>
					<tr<%= t.isActive() ? "" : " class=\"closed\"" %>>
						<td><%= t.getTransferCycle().getLabel() %></td>
						<td><%= h(t.getFromNumber()) %></td>
						<td><%= h(t.getToNumber()) %></td>
						<td class="num money"><%= MoneyUtil.won(t.getAmount()) %></td>
						<td><%= t.isActive() ? t.getNextRunAt().format(timeFormat) : "-" %></td>
						<td><%= t.getRunCount() %>회</td>
						<td><%= t.getEndDate() == null ? "없음" : t.getEndDate().toString() %></td>
						<td><span class="badge <%= t.isActive() ? "badge-ok" : "" %>"><%= t.getStatus().getLabel() %></span></td>
						<td>
<%			if (t.isActive()) { %>
							<form action="<%= ctx %>/schedule/auto-stop" method="post" onsubmit="return confirm('이 자동이체를 해지할까요?');">
								<input type="hidden" name="autoId" value="<%= t.getAutoTransferId() %>">
								<button type="submit" class="btn btn-sm">해지</button>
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
