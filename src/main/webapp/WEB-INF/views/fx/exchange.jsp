<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.util.Map, java.util.HashMap, java.math.BigDecimal, java.math.RoundingMode, java.text.DecimalFormat,
		java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO, bank.common.util.MoneyUtil,
		bank.fx.dto.Currency, bank.fx.dto.ExchangeRateDTO, bank.fx.dto.ForeignAccountDTO, bank.fx.dto.ExchangeHistoryDTO,
		bank.fx.dto.ExchangeStatus, bank.fx.dto.ExchangeType, bank.fx.job.ExchangeJob" %>
<%--
	외환 (성현작성) - GET /fx?tab=exchange|history (FxController)
	GET  /fx/rates                                                  실시간 환율 JSON (전광판이 5초마다 호출)
	POST /fx/open (pin, pin2)                                       외화 계좌 개설
	POST /fx/exchange (accountId, pin, currency, type, amount)      환전 신청 (5초 뒤 처리 스레드가 완료)
	POST /fx/close (accountId, pin)                                 외화 계좌 해지
	컨트롤러가 넘기는 값 : tab, rates (통화별 현재 환율), accounts (원화 계좌), foreignAccounts (외화 계좌, 1인 1계좌),
	                      histories (환전 내역), error, accountId·currency·type·amount (신청 실패했을 때 입력값)
--%>
<% request.setAttribute("pageTitle", "외환"); request.setAttribute("menu", "fx"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<ExchangeRateDTO> rates = (List<ExchangeRateDTO>) request.getAttribute("rates");
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	@SuppressWarnings("unchecked")
	List<ForeignAccountDTO> foreignAccounts = (List<ForeignAccountDTO>) request.getAttribute("foreignAccounts");
	@SuppressWarnings("unchecked")
	List<ExchangeHistoryDTO> histories = (List<ExchangeHistoryDTO>) request.getAttribute("histories");
	boolean exchangeTab = !"history".equals(request.getAttribute("tab"));
	String error = (String) request.getAttribute("error");

	// 신청 실패했을 때 다시 채울 값
	String pickedId = (String) request.getAttribute("accountId");
	String pickedCurrency = (String) request.getAttribute("currency");
	String pickedType = (String) request.getAttribute("type");
	String amount = (String) request.getAttribute("amount");

	// 외화 계좌 (1인 1계좌 -> 있으면 첫 번째)
	ForeignAccountDTO foreign = foreignAccounts.isEmpty() ? null : foreignAccounts.get(0);

	// 통화 -> 현재 환율 (외화 잔액의 원화 평가액 계산용)
	Map<Currency, BigDecimal> rateMap = new HashMap<>();
	for (ExchangeRateDTO r : rates) {
		rateMap.put(r.getCurrency(), r.getExchangeRate());
	}

	DecimalFormat rateFormat = new DecimalFormat("#,##0.00##");   // 환율 (소수 2 ~ 4자리)
	DecimalFormat fxFormat = new DecimalFormat("#,##0.00");       // 외화 금액 (소수 2자리)
	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");

	// 처리 중인 환전이 있으면 내역 탭이 잠시 뒤 스스로 새로고침
	boolean hasProcessing = false;
	for (ExchangeHistoryDTO x : histories) {
		if (x.isProcessing()) hasProcessing = true;
	}
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">외환</h1>
		<p class="page-desc">환율은 몇 초마다 바뀌어요. 환전은 신청한 순간의 환율로 계산하고, 잠시 처리한 뒤 완료돼요.</p>
	</div>

	<%-- ① 실시간 환율 전광판 (아래 스크립트가 5초마다 /fx/rates 로 갱신) --%>
	<section class="card" aria-labelledby="rate-title">
		<h2 id="rate-title" class="card-title">실시간 환율 <small class="form-help">1통화당 원 · <span class="up">상승 ▲</span> / <span class="down">하락 ▼</span></small></h2>
<% if (rates.isEmpty()) { %>
		<p class="empty">환율 정보를 준비하고 있어요. 잠시 후 새로고침해주세요.</p>
<% } else { %>
		<dl class="stat-tiles" id="rate-board" aria-live="polite">
<%	for (ExchangeRateDTO r : rates) {
		String code = r.getCurrency().name();
		String changeClass = r.isUp() ? "up" : r.isDown() ? "down" : "";
		String arrow = r.isUp() ? "▲" : r.isDown() ? "▼" : "-"; %>
			<div class="stat-tile">
				<dt><%= code %> <%= r.getCurrency().getLabel() %></dt>
				<dd>
					<span id="rate-<%= code %>" class="money"><%= rateFormat.format(r.getExchangeRate()) %></span>
					<small id="change-<%= code %>" class="<%= changeClass %>"><%= arrow %> <%= rateFormat.format(r.getChange().abs()) %></small>
				</dd>
			</div>
<%	} %>
		</dl>
<% } %>
	</section>

	<nav class="tabs" aria-label="환전 · 환전 내역 선택">
		<a href="<%= ctx %>/fx?tab=exchange"<%= exchangeTab ? " class=\"on\" aria-current=\"page\"" : "" %>>환전</a>
		<a href="<%= ctx %>/fx?tab=history"<%= exchangeTab ? "" : " class=\"on\" aria-current=\"page\"" %>>환전 내역</a>
	</nav>

<% if (exchangeTab) { %>
<%	if (error != null) { %>
	<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} %>

<%	if (foreign == null) { %>
	<%-- ② 외화 계좌가 없으면 개설 폼 --%>
	<section class="card narrow" aria-labelledby="open-title">
		<h2 id="open-title" class="card-title">외화 계좌 개설</h2>
		<p class="form-help" style="margin-bottom:16px">외화 계좌 하나로 USD · JPY · CNY · EUR 를 모두 보관해요. (1인 1계좌)</p>
		<form action="<%= ctx %>/fx/open" method="post">
			<div class="form-row">
				<div class="form-field">
					<label for="fx-open-pin">계좌 비밀번호 (숫자 4자리)</label>
					<input id="fx-open-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
				</div>
				<div class="form-field">
					<label for="fx-open-pin2">비밀번호 확인</label>
					<input id="fx-open-pin2" type="password" name="pin2" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
				</div>
			</div>
			<button type="submit" class="btn btn-primary btn-block">외화 계좌 만들기</button>
		</form>
	</section>
<%	} else { %>
	<%-- ② 내 외화 계좌 (통화별 잔액 + 지금 환율로 본 원화 평가액) --%>
	<section class="card" aria-labelledby="fa-title">
		<h2 id="fa-title" class="card-title">내 외화 계좌 <span class="form-help"><%= h(foreign.getAccountNumber()) %></span></h2>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">통화별 외화 잔액</caption>
				<thead>
					<tr><th scope="col">통화</th><th scope="col" class="num">보유 외화</th><th scope="col" class="num">원화 평가액 (지금 환율)</th></tr>
				</thead>
				<tbody>
<%		for (Currency c : Currency.values()) {
			BigDecimal held = foreign.getAmount(c);
			BigDecimal rate = rateMap.get(c);
			BigDecimal won = (rate == null) ? null : held.multiply(rate).setScale(0, RoundingMode.DOWN); %>
					<tr>
						<td><%= c.name() %> <span class="form-help"><%= c.getLabel() %></span></td>
						<td class="num money"><%= c.getSymbol() %> <%= fxFormat.format(held) %></td>
						<td class="num"><%= won == null ? "-" : MoneyUtil.won(won) %></td>
					</tr>
<%		} %>
				</tbody>
			</table>
		</div>
		<div style="margin-top:12px">
			<details class="inline-details">
				<summary class="btn btn-sm">외화 계좌 해지</summary>
				<form action="<%= ctx %>/fx/close" method="post" class="form-inline"
					onsubmit="return confirm('외화 계좌를 해지할까요? 남은 외화가 있으면 해지되지 않아요.');">
					<input type="hidden" name="accountId" value="<%= foreign.getAccountId() %>">
					<label class="sr-only" for="fx-close-pin">계좌 비밀번호</label>
					<input id="fx-close-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" placeholder="비밀번호" autocomplete="off">
					<button type="submit" class="btn btn-sm btn-danger">해지</button>
				</form>
			</details>
		</div>
	</section>

	<%-- ③ 환전 신청 --%>
	<section class="card narrow" aria-labelledby="ex-title">
		<h2 id="ex-title" class="card-title">환전 신청</h2>
<%		if (accounts.isEmpty()) { %>
		<div class="empty">
			<p>환전에 쓸 원화 계좌가 없어요.</p>
			<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
		</div>
<%		} else { %>
		<form action="<%= ctx %>/fx/exchange" method="post">
			<fieldset class="choice-group">
				<legend>구분</legend>
<%			for (ExchangeType t : ExchangeType.values()) {
				boolean checked = (pickedType == null) ? t == ExchangeType.BUY : t.name().equals(pickedType); %>
				<label class="choice">
					<input type="radio" name="type" value="<%= t.name() %>"<%= checked ? " checked" : "" %> required>
					<strong><%= t.getLabel() %></strong>
					<span class="form-help"><%= t == ExchangeType.BUY ? "원화 계좌에서 출금 → 외화 계좌로" : "외화 계좌에서 → 원화 계좌로 입금" %></span>
				</label>
<%			} %>
			</fieldset>
			<div class="form-field">
				<label for="ex-account">원화 계좌 (살 때 출금 · 팔 때 입금)</label>
				<select id="ex-account" name="accountId" required>
<%			for (AccountDTO a : accounts) {
				String id = String.valueOf(a.getAccountId()); %>
					<option value="<%= id %>"<%= id.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> · 잔액 <%= MoneyUtil.won(a.getBalance()) %></option>
<%			} %>
				</select>
			</div>
			<div class="form-row">
				<div class="form-field">
					<label for="ex-currency">통화</label>
					<select id="ex-currency" name="currency" required>
<%			for (Currency c : Currency.values()) { %>
						<option value="<%= c.name() %>"<%= c.name().equals(pickedCurrency) ? " selected" : "" %>><%= c.name() %> <%= c.getLabel() %></option>
<%			} %>
					</select>
				</div>
				<div class="form-field">
					<label for="ex-amount">외화 금액</label>
					<input id="ex-amount" type="text" name="amount" value="<%= h(amount) %>" required inputmode="decimal" placeholder="예) 100.00" autocomplete="off" aria-describedby="ex-estimate">
				</div>
			</div>
			<p id="ex-estimate" class="form-help" aria-live="polite" style="margin-bottom:16px">금액을 입력하면 예상 원화 금액을 보여드려요.</p>
			<div class="form-field">
				<label for="ex-pin">원화 계좌 비밀번호</label>
				<input id="ex-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
			</div>
			<button type="submit" class="btn btn-primary btn-block">환전 신청</button>
		</form>
<%		} %>
	</section>
<%	} %>
<% } else { %>
	<%-- ④ 환전 내역 --%>
	<section class="card" aria-labelledby="hi-title">
		<h2 id="hi-title" class="card-title">환전 내역 <%= histories.size() %>건</h2>
<%	if (hasProcessing) { %>
		<p class="form-help" role="status">처리 중인 환전이 있어요. 잠시 후 화면이 자동으로 새로고침돼요.</p>
<%	} %>
<%	if (histories.isEmpty()) { %>
		<p class="empty">환전한 내역이 없어요.</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">환전 내역 (최신순)</caption>
				<thead>
					<tr><th scope="col">신청 시각</th><th scope="col">구분</th><th scope="col" class="num">외화</th><th scope="col" class="num">적용 환율</th>
						<th scope="col" class="num">원화</th><th scope="col">원화 계좌</th><th scope="col">상태</th><th scope="col">완료 시각</th></tr>
				</thead>
				<tbody>
<%		for (ExchangeHistoryDTO x : histories) {
			String badge = x.getStatus() == ExchangeStatus.COMPLETED ? "badge-ok"
					: x.getStatus() == ExchangeStatus.FAILED ? "badge-error" : "badge-warn"; %>
					<tr>
						<td><%= x.getExchangeDate().format(timeFormat) %></td>
						<td><span class="badge <%= x.getExchangeType() == ExchangeType.BUY ? "badge-buy" : "badge-sell" %>"><%= x.getExchangeType().getLabel() %></span></td>
						<td class="num money"><%= x.getCurrency().name() %> <%= fxFormat.format(x.getExchangeAmount()) %></td>
						<td class="num"><%= rateFormat.format(x.getExchangeRate()) %></td>
						<td class="num money <%= x.getExchangeType() == ExchangeType.BUY ? "minus" : "plus" %>"><%= x.getExchangeType() == ExchangeType.BUY ? "-" : "+" %><%= MoneyUtil.won(x.getKrwAmount()) %></td>
						<td><%= h(x.getAccountNumber()) %></td>
						<td>
							<span class="badge <%= badge %>"><%= x.getStatus().getLabel() %></span>
<%			if (x.getFailReason() != null) { %>
							<span class="form-help"><%= h(x.getFailReason()) %></span>
<%			} %>
						</td>
						<td><%= x.getCompletedAt() == null ? "-" : x.getCompletedAt().format(timeFormat) %></td>
					</tr>
<%		} %>
				</tbody>
			</table>
		</div>
<%	} %>
	</section>
<% } %>
</div>

<script>
	// 실시간 환율 전광판 : 5초마다 /fx/rates 를 받아 숫자와 ▲▼ 를 바꿈 + 환전 예상 금액 계산
	(function () {
		var ctx = document.body.getAttribute("data-ctx") || "";
		var board = document.getElementById("rate-board");
		var rates = {};   // 통화 -> 현재 환율 (예상 금액 계산용)

		// 서버가 처음 그려 준 환율로 시작
<% for (ExchangeRateDTO r : rates) { %>
		rates["<%= r.getCurrency().name() %>"] = <%= r.getExchangeRate().toPlainString() %>;
<% } %>

		// 숫자 -> 1,234.5678 (소수 2 ~ 4자리)
		var fmt = function (n) {
			return Number(n).toLocaleString("ko-KR", { minimumFractionDigits: 2, maximumFractionDigits: 4 });
		};

		// 환율 1개 갱신 (상승 빨강 ▲ / 하락 파랑 ▼ - 국내 시세 표기)
		var paint = function (r) {
			var rateEl = document.getElementById("rate-" + r.code);
			var changeEl = document.getElementById("change-" + r.code);
			if (!rateEl || !changeEl) return;
			var change = Number(r.change);
			var before = rates[r.code];
			rateEl.textContent = fmt(r.rate);
			changeEl.textContent = (change > 0 ? "▲ " : change < 0 ? "▼ " : "- ") + fmt(Math.abs(change));
			changeEl.className = change > 0 ? "up" : change < 0 ? "down" : "";
			rates[r.code] = Number(r.rate);

			// 값이 바뀐 칸만 잠깐 빨강/파랑으로 물들임
			var tile = rateEl.closest(".stat-tile");
			if (tile && before !== undefined && before !== rates[r.code]) {
				tile.classList.remove("tick-up", "tick-down");
				void tile.offsetWidth;
				tile.classList.add(rates[r.code] > before ? "tick-up" : "tick-down");
			}
		};

		if (board) {
			setInterval(function () {
				fetch(ctx + "/fx/rates")
					.then(function (res) { return res.ok ? res.json() : null; })
					.then(function (list) {
						if (!list) return;
						list.forEach(paint);
						estimate();
					})
					.catch(function () { /* 네트워크 오류는 다음 확인 때 다시 */ });
			}, <%= bank.common.scheduler.TimeConfig.PRICE_TICK_SECONDS * 1000 %>);
		}

		// 환전 예상 원화 금액 (살 때 원 미만 올림, 팔 때 버림 - 서버와 같은 규칙)
		var amountEl = document.getElementById("ex-amount");
		var currencyEl = document.getElementById("ex-currency");
		var out = document.getElementById("ex-estimate");

		var estimate = function () {
			if (!amountEl || !out) return;
			var amount = Number(amountEl.value.replace(/,/g, ""));
			var code = currencyEl.value;
			var typeEl = document.querySelector("input[name=type]:checked");
			if (!amount || amount <= 0 || !rates[code] || !typeEl) {
				out.textContent = "금액을 입력하면 예상 원화 금액을 보여드려요.";
				return;
			}
			var raw = amount * rates[code];
			var won = typeEl.value === "BUY" ? Math.ceil(raw) : Math.floor(raw);
			out.textContent = (typeEl.value === "BUY" ? "예상 출금 " : "예상 입금 ") + won.toLocaleString("ko-KR")
					+ "원 (환율 " + fmt(rates[code]) + " 기준, 실제는 신청 순간 환율로 계산)";
		};

		if (amountEl) {
			amountEl.addEventListener("input", estimate);
			currencyEl.addEventListener("change", estimate);
			document.querySelectorAll("input[name=type]").forEach(function (el) {
				el.addEventListener("change", estimate);
			});
			estimate();
		}

		// 처리 중인 환전이 있으면 처리 시간이 지난 뒤 한 번 새로고침
<% if (!exchangeTab && hasProcessing) { %>
		setTimeout(function () { location.reload(); }, <%= (ExchangeJob.PROCESS_DELAY_SECONDS + 1) * 1000 %>);
<% } %>
	})();
</script>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>