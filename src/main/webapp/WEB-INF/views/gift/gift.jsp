<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO, bank.common.util.MoneyUtil,
		bank.gift.dto.GiftDTO, bank.gift.service.GiftService, bank.security.service.OtpManager" %>
<%--
	증여 (현호작성) - GET /gift?tab=send|history (GiftController)
	POST /gift/send (accountId, toNumber, receiverName, amount, pin, otp)   증여 (원금 출금 -> 30% 차감 -> 70% 입금)
	컨트롤러가 넘기는 값 : tab, accounts (보낼 수 있는 원화 계좌), gifts (보내고 받은 증여), error,
	                      accountId·toNumber·receiverName·amount (실패했을 때 입력값)
	받는 분 확인 : GET /account/receiver?toNumber= -> 이름 일부 (홍*동)
--%>
<% request.setAttribute("pageTitle", "증여"); request.setAttribute("menu", "transfer"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	@SuppressWarnings("unchecked")
	List<GiftDTO> gifts = (List<GiftDTO>) request.getAttribute("gifts");
	boolean sendTab = !"history".equals(request.getAttribute("tab"));
	String error = (String) request.getAttribute("error");

	// 실패했을 때 다시 채울 값
	String pickedId = (String) request.getAttribute("accountId");
	String toNumber = (String) request.getAttribute("toNumber");
	String receiverName = (String) request.getAttribute("receiverName");
	String amount = (String) request.getAttribute("amount");

	String taxRate = MoneyUtil.num(GiftService.TAX_RATE);
	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">증여</h1>
		<p class="page-desc">받는 분의 계좌번호와 이름이 맞아야 보낼 수 있어요. 보낸 금액의 <%= taxRate %>%를 차감하고 나머지가 입금돼요.</p>
	</div>

	<nav class="tabs" aria-label="증여하기 · 증여 내역 선택">
		<a href="<%= ctx %>/gift?tab=send"<%= sendTab ? " class=\"on\" aria-current=\"page\"" : "" %>>증여하기</a>
		<a href="<%= ctx %>/gift?tab=history"<%= sendTab ? "" : " class=\"on\" aria-current=\"page\"" %>>증여 내역</a>
	</nav>

<% if (sendTab) { %>
<%	if (accounts.isEmpty()) { %>
	<div class="card empty">
		<p>증여할 수 있는 계좌가 없어요.</p>
		<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
	</div>
<%	} else { %>
	<section class="card narrow" aria-labelledby="gift-title">
		<h2 id="gift-title" class="card-title">증여하기</h2>
<%		if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%		} %>
		<form action="<%= ctx %>/gift/send" method="post">
			<div class="form-field">
				<label for="gf-from">보내는 계좌</label>
				<select id="gf-from" name="accountId" required>
<%		for (AccountDTO a : accounts) {
			String id = String.valueOf(a.getAccountId()); %>
					<option value="<%= id %>"<%= id.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> · 잔액 <%= MoneyUtil.won(a.getBalance()) %></option>
<%		} %>
				</select>
			</div>

			<div class="form-field">
				<label for="gf-to">받는 계좌번호</label>
				<div class="form-inline">
					<input id="gf-to" type="text" name="toNumber" value="<%= h(toNumber) %>" required placeholder="110-00000001"
						pattern="\d{3}-\d{8}" maxlength="12" autocomplete="off" aria-describedby="gf-receiver">
					<button type="button" id="gf-check" class="btn btn-line">받는 분 확인</button>
				</div>
				<p id="gf-receiver" class="otp-msg" aria-live="polite"></p>
			</div>

			<div class="form-field">
				<label for="gf-name">받는 분 이름</label>
				<input id="gf-name" type="text" name="receiverName" value="<%= h(receiverName) %>" required maxlength="30"
					placeholder="계좌 주인 이름 전체" autocomplete="off">
			</div>

			<div class="form-field">
				<label for="gf-amount">증여 금액 (원)</label>
				<input id="gf-amount" type="text" name="amount" value="<%= h(amount) %>" required inputmode="numeric"
					placeholder="예) 100,000" autocomplete="off" aria-describedby="gf-calc">
			</div>

			<%-- 금액을 입력하면 차감액·받는 금액을 바로 보여 줌 (서버와 같이 원 미만 버림) --%>
			<dl id="gf-calc" class="stat-tiles gift-calc" aria-live="polite">
				<div class="stat-tile"><dt>보내는 금액</dt><dd class="money" id="gf-out">0원</dd></div>
				<div class="stat-tile"><dt>차감 (<%= taxRate %>%)</dt><dd class="money" id="gf-tax">0원</dd></div>
				<div class="stat-tile"><dt>받는 분 입금</dt><dd class="money plus" id="gf-in">0원</dd></div>
			</dl>

			<div class="form-row">
				<div class="form-field">
					<label for="gf-pin">계좌 비밀번호</label>
					<input id="gf-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
				</div>
				<div class="form-field">
					<label for="gf-otp">인증번호 (<%= OtpManager.largeAmountText() %> 이상)</label>
					<div class="form-inline">
						<input id="gf-otp" type="text" name="otp" inputmode="numeric" pattern="\d{6}" maxlength="6" autocomplete="one-time-code" aria-describedby="otp-msg">
						<button type="button" class="btn btn-line" data-otp-purpose="GIFT" data-otp-target="otp-msg">받기</button>
					</div>
					<p id="otp-msg" class="otp-msg" aria-live="polite"></p>
				</div>
			</div>

			<p class="form-help">1일 한도 <%= MoneyUtil.won(MoneyUtil.DAILY_TRANSFER_LIMIT) %> (이체와 합산) · 보낸 뒤에는 취소할 수 없어요.</p>
			<button type="submit" class="btn btn-primary btn-block" style="margin-top:12px">증여하기</button>
		</form>
	</section>
<%	} %>
<% } else { %>
	<section class="card" aria-labelledby="gh-title">
		<h2 id="gh-title" class="card-title">증여 내역 <%= gifts.size() %>건</h2>
<%	if (gifts.isEmpty()) { %>
		<p class="empty">보내거나 받은 증여가 없어요.</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">증여 내역 (최신순)</caption>
				<thead>
					<tr><th scope="col">일시</th><th scope="col">구분</th><th scope="col">상대</th><th scope="col">보낸 계좌 → 받은 계좌</th>
						<th scope="col" class="num">증여 금액</th><th scope="col" class="num">차감</th><th scope="col" class="num">내 계좌</th></tr>
				</thead>
				<tbody>
<%		for (GiftDTO g : gifts) { %>
					<tr>
						<td><%= g.getGiftDate().format(timeFormat) %></td>
						<td><span class="badge <%= g.isSent() ? "" : "badge-info" %>"><%= g.isSent() ? "보냄" : "받음" %></span></td>
						<td><%= h(g.isSent() ? g.getReceiverName() : g.getSenderName()) %></td>
						<td><%= h(g.getFromAccountNumber()) %> → <%= h(g.getToAccountNumber()) %></td>
						<td class="num"><%= MoneyUtil.won(g.getGiftAmount()) %></td>
						<td class="num"><%= MoneyUtil.won(g.getTaxAmount()) %> <small class="form-help">(<%= MoneyUtil.num(g.getTaxRate()) %>%)</small></td>
						<td class="num money <%= g.isSent() ? "minus" : "plus" %>"><%= g.isSent() ? "-" + MoneyUtil.won(g.getGiftAmount()) : "+" + MoneyUtil.won(g.getReceiveAmount()) %></td>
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
	(function () {
		var ctx = document.body.getAttribute("data-ctx") || "";

		// 받는 분 확인 : 계좌번호로 이름 일부(홍*동)를 받아 보여 줌
		var btn = document.getElementById("gf-check");
		if (btn) {
			var input = document.getElementById("gf-to");
			var out = document.getElementById("gf-receiver");
			btn.addEventListener("click", function () {
				var number = input.value.trim();
				if (number === "") {
					out.textContent = "받는 계좌번호를 입력해주세요.";
					return;
				}
				fetch(ctx + "/account/receiver?toNumber=" + encodeURIComponent(number))
					.then(function (r) {
						return r.text().then(function (text) { return { ok: r.ok, text: text }; });
					})
					.then(function (res) {
						out.textContent = res.ok ? "받는 분 : " + res.text + " 님 (이름은 전체를 입력해주세요)" : res.text;
					})
					.catch(function () { out.textContent = "확인하지 못했습니다. 잠시 후 다시 시도해주세요."; });
			});
		}

		// 차감액·받는 금액 미리 계산 (차감 = 원 미만 버림)
		var amountEl = document.getElementById("gf-amount");
		if (amountEl) {
			var rate = <%= GiftService.TAX_RATE.toPlainString() %>;
			var won = function (n) { return n.toLocaleString("ko-KR") + "원"; };
			var calc = function () {
				var n = parseInt(amountEl.value.replace(/[^0-9]/g, ""), 10) || 0;
				var tax = Math.floor(n * rate / 100);
				document.getElementById("gf-out").textContent = won(n);
				document.getElementById("gf-tax").textContent = won(tax);
				document.getElementById("gf-in").textContent = won(n - tax);
			};
			amountEl.addEventListener("input", calc);
			calc();
		}
	})();
</script>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
