<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, bank.account.dto.AccountDTO, bank.common.util.MoneyUtil, bank.security.service.OtpManager" %>
<%--
	계좌이체 (현호작성) - GET /account/transfer 화면, POST /account/transfer 처리 (AccountController)
	보내는 값 : accountId, toNumber, amount, pin, otp (100만원 이상일 때)
	컨트롤러가 넘기는 값 : accounts (보낼 수 있는 원화 계좌), toNumber·amount (실패했을 때 입력값), error
	받는 분 확인 : GET /account/receiver?toNumber= -> 이름 일부 (홍*동), 없는 계좌면 400 + 안내 글자
--%>
<% request.setAttribute("pageTitle", "계좌이체"); request.setAttribute("menu", "transfer"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	String error = (String) request.getAttribute("error");
	String toNumber = (String) request.getAttribute("toNumber");
	String amount = (String) request.getAttribute("amount");
	String pickedId = request.getParameter("accountId");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">계좌이체</h1>
		<p class="page-desc">1일 이체 한도 <%= MoneyUtil.won(MoneyUtil.DAILY_TRANSFER_LIMIT) %> · <%= OtpManager.largeAmountText() %> 이상은 인증번호(OTP)가 필요해요.</p>
	</div>

<% if (accounts.isEmpty()) { %>
	<div class="card empty">
		<p>이체할 수 있는 계좌가 없어요.</p>
		<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
	</div>
<% } else { %>
	<section class="card narrow">
<%	if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} %>
		<form action="<%= ctx %>/account/transfer" method="post">
			<div class="form-field">
				<label for="tr-from">보내는 계좌</label>
				<select id="tr-from" name="accountId" required>
<%	for (AccountDTO a : accounts) {
		String id = String.valueOf(a.getAccountId()); %>
					<option value="<%= id %>"<%= id.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> · 잔액 <%= MoneyUtil.won(a.getBalance()) %></option>
<%	} %>
				</select>
			</div>

			<div class="form-field">
				<label for="tr-to">받는 계좌번호</label>
				<div class="form-inline">
					<input id="tr-to" type="text" name="toNumber" value="<%= h(toNumber) %>" required placeholder="110-00000001"
						pattern="\d{3}-\d{8}" maxlength="12" autocomplete="off" aria-describedby="tr-receiver">
					<button type="button" id="tr-check" class="btn btn-line">받는 분 확인</button>
				</div>
				<p id="tr-receiver" class="otp-msg" aria-live="polite"></p>
			</div>

			<div class="form-field">
				<label for="tr-amount">보낼 금액 (원)</label>
				<input id="tr-amount" type="text" name="amount" value="<%= h(amount) %>" required inputmode="numeric" placeholder="예) 30,000" autocomplete="off">
			</div>

			<div class="form-row">
				<div class="form-field">
					<label for="tr-pin">계좌 비밀번호</label>
					<input id="tr-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
				</div>
				<div class="form-field">
					<label for="tr-otp">인증번호 (<%= OtpManager.largeAmountText() %> 이상)</label>
					<div class="form-inline">
						<input id="tr-otp" type="text" name="otp" inputmode="numeric" pattern="\d{6}" maxlength="6" autocomplete="one-time-code" aria-describedby="otp-msg">
						<button type="button" class="btn btn-line" data-otp-purpose="TRANSFER" data-otp-target="otp-msg">받기</button>
					</div>
					<p id="otp-msg" class="otp-msg" aria-live="polite"></p>
				</div>
			</div>

			<button type="submit" class="btn btn-primary btn-block">이체하기</button>
		</form>
	</section>
<% } %>
</div>

<script>
	// 받는 분 확인 : 계좌번호로 이름 일부(홍*동)를 받아 보여 줌 -> 잘못 보내는 일을 막음
	(function () {
		var btn = document.getElementById("tr-check");
		if (!btn) return;
		var ctx = document.body.getAttribute("data-ctx") || "";
		var input = document.getElementById("tr-to");
		var out = document.getElementById("tr-receiver");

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
					out.textContent = res.ok ? "받는 분 : " + res.text + " 님" : res.text;
				})
				.catch(function () { out.textContent = "확인하지 못했습니다. 잠시 후 다시 시도해주세요."; });
		});
	})();
</script>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
