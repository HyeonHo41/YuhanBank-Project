<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.math.BigDecimal, java.math.RoundingMode, java.text.DecimalFormat, java.time.format.DateTimeFormatter,
		bank.account.dto.AccountDTO, bank.account.dto.AccountStatus, bank.account.dto.TransactionDTO, bank.common.util.MoneyUtil,
		bank.fx.dto.ExchangeRateDTO, bank.metal.dto.MetalPriceDTO" %>
<%--
	메인 (현호작성) - GET /main (MainController), 관리자는 컨트롤러가 /admin 으로 보냄
	컨트롤러가 넘기는 값 : accounts (내 계좌 목록), total (원화 잔액 합계), recent (최근 거래 5건),
	                      savingsCount, depositCount, cardCount (진행 중 상품 수), unread (안 읽은 알림 수),
	                      rates (환율), prices (금·은 시세) -> 아래 스크립트가 /fx/rates · /metal/prices 로 실시간 갱신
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

	@SuppressWarnings("unchecked")
	List<ExchangeRateDTO> rates = (List<ExchangeRateDTO>) request.getAttribute("rates");
	@SuppressWarnings("unchecked")
	List<MetalPriceDTO> prices = (List<MetalPriceDTO>) request.getAttribute("prices");
	DecimalFormat rateFormat = new DecimalFormat("#,##0.00##");   // 환율 (소수 2 ~ 4자리)
	DecimalFormat priceFormat = new DecimalFormat("#,##0.##");    // 금·은 1g 시세
	DecimalFormat pctFormat = new DecimalFormat("0.00");
%>
<%!
	// 등락 클래스 / 화살표 / 등락률(%) - 시세 카드 공통
	private String dir(BigDecimal change) {
		return change.signum() > 0 ? "up" : change.signum() < 0 ? "down" : "";
	}

	private String arrow(BigDecimal change) {
		return change.signum() > 0 ? "▲" : change.signum() < 0 ? "▼" : "-";
	}

	private BigDecimal pct(BigDecimal change, BigDecimal prev) {
		if (prev == null || prev.signum() == 0) return BigDecimal.ZERO;
		return change.multiply(BigDecimal.valueOf(100)).divide(prev, 2, RoundingMode.HALF_UP);
	}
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
		<a class="btn" href="<%= ctx %>/gift">증여</a>
		<a class="btn" href="<%= ctx %>/account/open">계좌 개설</a>
	</nav>

	<%-- ③ 오늘의 시세 (환율 · 금·은) : 5초마다 갱신, 오르면 빨강 ▲ / 내리면 파랑 ▼ --%>
<% if (!rates.isEmpty() || !prices.isEmpty()) { %>
	<section class="card market" aria-labelledby="mk-title">
		<div class="market-top">
			<h2 id="mk-title" class="card-title">오늘의 시세</h2>
			<p class="market-live"><span class="live-dot" aria-hidden="true"></span>실시간 · <span id="mk-time">방금</span> 갱신</p>
		</div>

		<div class="market-board">
<%	if (!rates.isEmpty()) { %>
			<div class="market-group">
				<div class="market-group-head">
					<h3>환율 <small>1통화당 원</small></h3>
					<a href="<%= ctx %>/fx">환전하기 →</a>
				</div>
				<ul class="market-tiles" id="mk-fx">
<%		for (ExchangeRateDTO r : rates) {
			String code = r.getCurrency().name(); %>
					<li class="market-tile" data-code="<%= code %>">
						<div class="market-head">
							<span class="market-icon fx" aria-hidden="true"><%= r.getCurrency().getSymbol() %></span>
							<span class="market-name"><%= r.getCurrency().getLabel() %> <small><%= code %></small></span>
						</div>
						<p class="market-price"><span class="mk-value"><%= rateFormat.format(r.getExchangeRate()) %></span><small>원</small></p>
						<p class="market-change mk-change <%= dir(r.getChange()) %>"><%= arrow(r.getChange()) %> <%= rateFormat.format(r.getChange().abs()) %>
							<span class="market-pct">(<%= pctFormat.format(pct(r.getChange(), r.getPrevRate()).abs()) %>%)</span></p>
					</li>
<%		} %>
				</ul>
			</div>
<%	} %>
<%	if (!prices.isEmpty()) { %>
			<div class="market-group">
				<div class="market-group-head">
					<h3>금·은 <small>1g당 원</small></h3>
					<a href="<%= ctx %>/metal">거래하기 →</a>
				</div>
				<ul class="market-tiles metal" id="mk-metal">
<%		for (MetalPriceDTO p : prices) {
			String code = p.getMetalType().name(); %>
					<li class="market-tile" data-code="<%= code %>">
						<div class="market-head">
							<span class="market-icon <%= code.toLowerCase() %>" aria-hidden="true"><%= "GOLD".equals(code) ? "Au" : "Ag" %></span>
							<span class="market-name"><%= p.getMetalType().getLabel() %> <small><%= code %></small></span>
						</div>
						<p class="market-price"><span class="mk-value"><%= priceFormat.format(p.getPricePerGram()) %></span><small>원</small></p>
						<p class="market-change mk-change <%= dir(p.getChange()) %>"><%= arrow(p.getChange()) %> <%= priceFormat.format(p.getChange().abs()) %>
							<span class="market-pct">(<%= pctFormat.format(pct(p.getChange(), p.getPrevPrice()).abs()) %>%)</span></p>
					</li>
<%		} %>
				</ul>
			</div>
<%	} %>
		</div>
	</section>
<% } %>

	<%-- ④ 내 계좌 --%>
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

	<%-- ⑤ 최근 거래 --%>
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

<script>
	// 오늘의 시세 : 5초마다 환율·금은 시세를 받아 숫자·화살표·등락률을 바꾸고, 바뀐 칸을 잠깐 물들임
	(function () {
		var fxBox = document.getElementById("mk-fx");
		var metalBox = document.getElementById("mk-metal");
		if (!fxBox && !metalBox) return;
		var ctx = document.body.getAttribute("data-ctx") || "";
		var timeEl = document.getElementById("mk-time");

		var fmt = function (n, min, max) {
			return Number(n).toLocaleString("ko-KR", { minimumFractionDigits: min, maximumFractionDigits: max });
		};

		// 카드 1개 갱신 (value : 현재 값, change : 직전 대비)
		var paint = function (box, code, value, change, min, max) {
			var tile = box.querySelector('[data-code="' + code + '"]');
			if (!tile) return;
			var valueEl = tile.querySelector(".mk-value");
			var changeEl = tile.querySelector(".mk-change");
			var before = valueEl.textContent;
			var prev = value - change;
			var pct = prev === 0 ? 0 : Math.abs(change / prev * 100);

			valueEl.textContent = fmt(value, min, max);
			changeEl.className = "market-change mk-change " + (change > 0 ? "up" : change < 0 ? "down" : "");
			changeEl.innerHTML = (change > 0 ? "▲ " : change < 0 ? "▼ " : "- ") + fmt(Math.abs(change), min, max)
					+ ' <span class="market-pct">(' + pct.toFixed(2) + "%)</span>";

			if (before !== valueEl.textContent) {
				tile.classList.remove("tick-up", "tick-down");
				void tile.offsetWidth;
				tile.classList.add(change >= 0 ? "tick-up" : "tick-down");
			}
		};

		var load = function (url, box, key, min, max) {
			if (!box) return Promise.resolve();
			return fetch(ctx + url)
				.then(function (res) { return res.ok ? res.json() : null; })
				.then(function (list) {
					if (!list) return;
					list.forEach(function (x) { paint(box, x.code, Number(x[key]), Number(x.change), min, max); });
				});
		};

		setInterval(function () {
			Promise.all([
				load("/fx/rates", fxBox, "rate", 2, 4),
				load("/metal/prices", metalBox, "price", 0, 2)
			]).then(function () {
				var d = new Date(), two = function (n) { return (n < 10 ? "0" : "") + n; };
				timeEl.textContent = two(d.getHours()) + ":" + two(d.getMinutes()) + ":" + two(d.getSeconds());
			}).catch(function () { /* 네트워크 오류는 다음 확인 때 다시 */ });
		}, <%= bank.common.scheduler.TimeConfig.PRICE_TICK_SECONDS * 1000 %>);
	})();
</script>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
