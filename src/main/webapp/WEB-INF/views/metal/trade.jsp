<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.util.Map, java.util.HashMap, java.math.BigDecimal, java.text.DecimalFormat,
		java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO, bank.common.util.MoneyUtil,
		bank.metal.dto.MetalType, bank.metal.dto.MetalTradeType, bank.metal.dto.MetalPriceDTO,
		bank.metal.dto.MetalHoldingDTO, bank.metal.dto.MetalHistoryDTO" %>
<%--
	금·은 (성현작성) - GET /metal?tab=trade|history (MetalController)
	GET  /metal/prices                                                        실시간 시세 JSON (전광판이 5초마다 호출)
	POST /metal/trade (accountId, pin, metalType, tradeType, gram)            매수·매도 (바로 처리)
	컨트롤러가 넘기는 값 : tab, prices (종류별 현재 시세), accounts (원화 계좌), holdings (내 보유량, 안 산 종류는 없음),
	                      histories (거래 내역), error, accountId·metalType·tradeType·gram (거래 실패했을 때 입력값)
--%>
<% request.setAttribute("pageTitle", "금·은"); request.setAttribute("menu", "metal"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<MetalPriceDTO> prices = (List<MetalPriceDTO>) request.getAttribute("prices");
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	@SuppressWarnings("unchecked")
	List<MetalHoldingDTO> holdings = (List<MetalHoldingDTO>) request.getAttribute("holdings");
	@SuppressWarnings("unchecked")
	List<MetalHistoryDTO> histories = (List<MetalHistoryDTO>) request.getAttribute("histories");
	boolean tradeTab = !"history".equals(request.getAttribute("tab"));
	String error = (String) request.getAttribute("error");

	// 거래 실패했을 때 다시 채울 값
	String pickedId = (String) request.getAttribute("accountId");
	String pickedMetal = (String) request.getAttribute("metalType");
	String pickedTrade = (String) request.getAttribute("tradeType");
	String gram = (String) request.getAttribute("gram");

	// 종류 -> 현재 시세 / 보유량 (한 번도 안 산 종류는 0g)
	Map<MetalType, BigDecimal> priceMap = new HashMap<>();
	for (MetalPriceDTO p : prices) {
		priceMap.put(p.getMetalType(), p.getPricePerGram());
	}
	Map<MetalType, MetalHoldingDTO> holdingMap = new HashMap<>();
	for (MetalHoldingDTO m : holdings) {
		holdingMap.put(m.getMetalType(), m);
	}

	DecimalFormat priceFormat = new DecimalFormat("#,##0.##");   // 1g당 시세 (소수 2자리까지)
	DecimalFormat gramFormat = new DecimalFormat("#,##0.0000");   // 중량 (소수 4자리)
	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">금·은</h1>
		<p class="page-desc">시세는 몇 초마다 바뀌어요. 매수·매도는 그 순간의 시세로 바로 처리돼요.</p>
	</div>

	<%-- ① 실시간 시세 전광판 (아래 스크립트가 5초마다 /metal/prices 로 갱신) --%>
	<section class="card" aria-labelledby="price-title">
		<h2 id="price-title" class="card-title">실시간 시세 <small class="form-help">1g당 원 · <span class="up">상승 ▲</span> / <span class="down">하락 ▼</span></small></h2>
<% if (prices.isEmpty()) { %>
		<p class="empty">시세 정보를 준비하고 있어요. 잠시 후 새로고침해주세요.</p>
<% } else { %>
		<dl class="stat-tiles" id="price-board" aria-live="polite">
<%	for (MetalPriceDTO p : prices) {
		String code = p.getMetalType().name();
		String changeClass = p.isUp() ? "up" : p.isDown() ? "down" : "";
		String arrow = p.isUp() ? "▲" : p.isDown() ? "▼" : "-"; %>
			<div class="stat-tile">
				<dt><%= p.getMetalType().getLabel() %> (<%= code %>)</dt>
				<dd>
					<span id="price-<%= code %>" class="money"><%= priceFormat.format(p.getPricePerGram()) %>원</span>
					<small id="change-<%= code %>" class="<%= changeClass %>"><%= arrow %> <%= priceFormat.format(p.getChange().abs()) %></small>
				</dd>
			</div>
<%	} %>
		</dl>
<% } %>
	</section>

	<nav class="tabs" aria-label="매수·매도 · 거래 내역 선택">
		<a href="<%= ctx %>/metal?tab=trade"<%= tradeTab ? " class=\"on\" aria-current=\"page\"" : "" %>>매수·매도</a>
		<a href="<%= ctx %>/metal?tab=history"<%= tradeTab ? "" : " class=\"on\" aria-current=\"page\"" %>>거래 내역</a>
	</nav>

<% if (tradeTab) { %>
	<%-- ② 내 보유량 (지금 시세로 본 평가액) --%>
	<section class="card" aria-labelledby="hold-title">
		<h2 id="hold-title" class="card-title">내 보유량</h2>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">금·은 보유량</caption>
				<thead>
					<tr><th scope="col">종류</th><th scope="col" class="num">보유량</th><th scope="col" class="num">평가액 (지금 시세, 원 미만 버림)</th></tr>
				</thead>
				<tbody>
<%	for (MetalType t : MetalType.values()) {
		MetalHoldingDTO m = holdingMap.get(t);
		BigDecimal held = (m == null) ? BigDecimal.ZERO : m.getMetalAmount();
		BigDecimal price = priceMap.get(t);
		BigDecimal value = (m == null || price == null) ? BigDecimal.ZERO : m.getValue(price); %>
					<tr>
						<td><%= t.getLabel() %></td>
						<td class="num money"><%= gramFormat.format(held) %>g</td>
						<td class="num"><%= price == null ? "-" : MoneyUtil.won(value) %></td>
					</tr>
<%	} %>
				</tbody>
			</table>
		</div>
	</section>

	<%-- ③ 매수·매도 --%>
	<section class="card narrow" aria-labelledby="trade-title">
		<h2 id="trade-title" class="card-title">매수·매도</h2>
<%	if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} %>
<%	if (accounts.isEmpty()) { %>
		<div class="empty">
			<p>거래에 쓸 원화 계좌가 없어요.</p>
			<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
		</div>
<%	} else { %>
		<form action="<%= ctx %>/metal/trade" method="post">
			<fieldset class="choice-group">
				<legend>구분</legend>
<%		for (MetalTradeType t : MetalTradeType.values()) {
			boolean checked = (pickedTrade == null) ? t == MetalTradeType.BUY : t.name().equals(pickedTrade); %>
				<label class="choice">
					<input type="radio" name="tradeType" value="<%= t.name() %>"<%= checked ? " checked" : "" %> required>
					<strong><%= t.getLabel() %></strong>
					<span class="form-help"><%= t == MetalTradeType.BUY ? "원화 계좌에서 출금 → 보유량 증가" : "보유량 감소 → 원화 계좌로 입금" %></span>
				</label>
<%		} %>
			</fieldset>
			<div class="form-field">
				<label for="mt-account">원화 계좌 (매수 출금 · 매도 입금)</label>
				<select id="mt-account" name="accountId" required>
<%		for (AccountDTO a : accounts) {
			String id = String.valueOf(a.getAccountId()); %>
					<option value="<%= id %>"<%= id.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> · 잔액 <%= MoneyUtil.won(a.getBalance()) %></option>
<%		} %>
				</select>
			</div>
			<div class="form-row">
				<div class="form-field">
					<label for="mt-type">종류</label>
					<select id="mt-type" name="metalType" required>
<%		for (MetalType t : MetalType.values()) { %>
						<option value="<%= t.name() %>"<%= t.name().equals(pickedMetal) ? " selected" : "" %>><%= t.getLabel() %></option>
<%		} %>
					</select>
				</div>
				<div class="form-field">
					<label for="mt-gram">중량 (g)</label>
					<input id="mt-gram" type="text" name="gram" value="<%= h(gram) %>" required inputmode="decimal" placeholder="예) 1.5" autocomplete="off" aria-describedby="mt-estimate">
				</div>
			</div>
			<p id="mt-estimate" class="form-help" aria-live="polite" style="margin-bottom:16px">중량을 입력하면 예상 금액을 보여드려요.</p>
			<div class="form-field">
				<label for="mt-pin">원화 계좌 비밀번호</label>
				<input id="mt-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
			</div>
			<button type="submit" class="btn btn-primary btn-block">거래하기</button>
		</form>
<%	} %>
	</section>
<% } else { %>
	<%-- ④ 거래 내역 --%>
	<section class="card" aria-labelledby="mh-title">
		<h2 id="mh-title" class="card-title">거래 내역 <%= histories.size() %>건</h2>
<%	if (histories.isEmpty()) { %>
		<p class="empty">거래한 내역이 없어요.</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">금·은 거래 내역 (최신순)</caption>
				<thead>
					<tr><th scope="col">거래 시각</th><th scope="col">종류</th><th scope="col">구분</th><th scope="col" class="num">중량</th>
						<th scope="col" class="num">1g당 가격</th><th scope="col" class="num">원화</th><th scope="col">원화 계좌</th></tr>
				</thead>
				<tbody>
<%		for (MetalHistoryDTO x : histories) {
			boolean buy = x.getTradeType() == MetalTradeType.BUY; %>
					<tr>
						<td><%= x.getMetalDate().format(timeFormat) %></td>
						<td><%= x.getMetalType().getLabel() %></td>
						<td><span class="badge <%= buy ? "badge-buy" : "badge-sell" %>"><%= x.getTradeType().getLabel() %></span></td>
						<td class="num money"><%= gramFormat.format(x.getMetalAmount()) %>g</td>
						<td class="num"><%= priceFormat.format(x.getMetalPrice()) %>원</td>
						<td class="num money <%= buy ? "minus" : "plus" %>"><%= buy ? "-" : "+" %><%= MoneyUtil.won(x.getTotalAmount()) %></td>
						<td><%= h(x.getAccountNumber()) %></td>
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
	// 실시간 금·은 시세 전광판 : 5초마다 /metal/prices 를 받아 숫자와 ▲▼ 를 바꿈 + 거래 예상 금액 계산
	(function () {
		var ctx = document.body.getAttribute("data-ctx") || "";
		var board = document.getElementById("price-board");
		var prices = {};   // 종류 -> 1g당 시세 (예상 금액 계산용)

		// 서버가 처음 그려 준 시세로 시작
<% for (MetalPriceDTO p : prices) { %>
		prices["<%= p.getMetalType().name() %>"] = <%= p.getPricePerGram().toPlainString() %>;
<% } %>

		// 숫자 -> 190,123.45 (소수 2자리까지)
		var fmt = function (n) {
			return Number(n).toLocaleString("ko-KR", { maximumFractionDigits: 2 });
		};

		// 시세 1개 갱신 (상승 빨강 ▲ / 하락 파랑 ▼ - 국내 시세 표기)
		var paint = function (p) {
			var priceEl = document.getElementById("price-" + p.code);
			var changeEl = document.getElementById("change-" + p.code);
			if (!priceEl || !changeEl) return;
			var change = Number(p.change);
			var before = prices[p.code];
			priceEl.textContent = fmt(p.price) + "원";
			changeEl.textContent = (change > 0 ? "▲ " : change < 0 ? "▼ " : "- ") + fmt(Math.abs(change));
			changeEl.className = change > 0 ? "up" : change < 0 ? "down" : "";
			prices[p.code] = Number(p.price);

			// 값이 바뀐 칸만 잠깐 빨강/파랑으로 물들임
			var tile = priceEl.closest(".stat-tile");
			if (tile && before !== undefined && before !== prices[p.code]) {
				tile.classList.remove("tick-up", "tick-down");
				void tile.offsetWidth;
				tile.classList.add(prices[p.code] > before ? "tick-up" : "tick-down");
			}
		};

		if (board) {
			setInterval(function () {
				fetch(ctx + "/metal/prices")
					.then(function (res) { return res.ok ? res.json() : null; })
					.then(function (list) {
						if (!list) return;
						list.forEach(paint);
						estimate();
					})
					.catch(function () { /* 네트워크 오류는 다음 확인 때 다시 */ });
			}, <%= bank.common.scheduler.TimeConfig.PRICE_TICK_SECONDS * 1000 %>);
		}

		// 거래 예상 금액 (매수 원 미만 올림, 매도 버림 - 서버와 같은 규칙)
		var gramEl = document.getElementById("mt-gram");
		var typeEl = document.getElementById("mt-type");
		var out = document.getElementById("mt-estimate");

		var estimate = function () {
			if (!gramEl || !out) return;
			var gram = Number(gramEl.value.replace(/,/g, ""));
			var code = typeEl.value;
			var tradeEl = document.querySelector("input[name=tradeType]:checked");
			if (!gram || gram <= 0 || !prices[code] || !tradeEl) {
				out.textContent = "중량을 입력하면 예상 금액을 보여드려요.";
				return;
			}
			var raw = gram * prices[code];
			var won = tradeEl.value === "BUY" ? Math.ceil(raw) : Math.floor(raw);
			out.textContent = (tradeEl.value === "BUY" ? "예상 출금 " : "예상 입금 ") + won.toLocaleString("ko-KR")
					+ "원 (1g " + fmt(prices[code]) + "원 기준, 실제는 거래 순간 시세로 계산)";
		};

		if (gramEl) {
			gramEl.addEventListener("input", estimate);
			typeEl.addEventListener("change", estimate);
			document.querySelectorAll("input[name=tradeType]").forEach(function (el) {
				el.addEventListener("change", estimate);
			});
			estimate();
		}
	})();
</script>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>