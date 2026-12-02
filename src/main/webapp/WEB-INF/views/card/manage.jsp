<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.math.BigDecimal, java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO, bank.card.dto.CardDTO, bank.card.dto.CardStatus, bank.common.util.MoneyUtil" %>
<%--
	카드 (현호작성) - GET /card (CardController)
	POST /card/issue (accountId, pin, pin2, limit)        카드 발급
	POST /card/limit (cardId, limit)                       한도 변경
	POST /card/status (cardId, status = LOCKED | ACTIVE)   분실 정지 · 정지 해제
	POST /card/pin (cardId, oldPin, newPin, newPin2)       카드 비밀번호 변경
	POST /card/close (cardId)                              카드 해지
	컨트롤러가 넘기는 값 : cards (내 카드, 해지 카드는 아래쪽), accounts (연결할 원화 계좌), maxLimit (최대 한도),
	                      error·accountId·limit (발급 실패했을 때) / 발급 외 결과는 flash 로 나옴
--%>
<% request.setAttribute("pageTitle", "카드"); request.setAttribute("menu", "card"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<CardDTO> cards = (List<CardDTO>) request.getAttribute("cards");
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	BigDecimal maxLimit = (BigDecimal) request.getAttribute("maxLimit");
	String error = (String) request.getAttribute("error");
	String pickedId = (String) request.getAttribute("accountId");
	String limit = (String) request.getAttribute("limit");

	DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">카드</h1>
		<p class="page-desc">내 입출금·저축 계좌에 연결된 체크카드를 발급하고 관리해요.</p>
	</div>

	<%-- ① 내 카드 --%>
	<section aria-labelledby="card-list-title">
		<h2 id="card-list-title" class="card-title">내 카드 <%= cards.size() %>장</h2>
<% if (cards.isEmpty()) { %>
		<div class="card empty">발급한 카드가 없어요. 아래에서 첫 카드를 만들어 보세요.</div>
<% } else { %>
		<div class="card-grid">
<%	for (CardDTO c : cards) {
		long id = c.getCardId();
		String badge = c.isActive() ? "badge-ok" : (c.getStatus() == CardStatus.LOCKED ? "badge-error" : ""); %>
			<article class="bank-card<%= c.isClosed() ? " closed" : "" %><%= c.getStatus() == CardStatus.LOCKED ? " locked" : "" %>" aria-labelledby="card-no-<%= id %>">
				<div class="bank-card-face">
					<span class="bank-card-brand">YuhanBank</span>
					<span id="card-no-<%= id %>" class="bank-card-no"><%= h(c.getCardNumber()) %></span>
					<span class="bank-card-sub">연결 계좌 <%= h(c.getAccountNumber()) %></span>
				</div>
				<dl class="bank-card-info">
					<div><dt>상태</dt><dd><span class="badge <%= badge %>"><%= c.getStatus().getLabel() %></span></dd></div>
					<div><dt>한도</dt><dd class="money"><%= MoneyUtil.won(c.getCardLimit()) %></dd></div>
					<div><dt>발급일</dt><dd><%= c.getIssuedAt().format(dateFormat) %></dd></div>
				</dl>

<%		if (!c.isClosed()) { %>
				<div class="bank-card-actions">
					<%-- 분실 정지 / 정지 해제 --%>
					<form action="<%= ctx %>/card/status" method="post">
						<input type="hidden" name="cardId" value="<%= id %>">
						<input type="hidden" name="status" value="<%= c.isActive() ? "LOCKED" : "ACTIVE" %>">
						<button type="submit" class="btn btn-sm"><%= c.isActive() ? "분실 정지" : "정지 해제" %></button>
					</form>

					<%-- 한도 변경 --%>
					<details class="inline-details">
						<summary class="btn btn-sm">한도 변경</summary>
						<form action="<%= ctx %>/card/limit" method="post" class="form-inline">
							<input type="hidden" name="cardId" value="<%= id %>">
							<label class="sr-only" for="limit-<%= id %>">새 한도 (원)</label>
							<input id="limit-<%= id %>" type="text" name="limit" required inputmode="numeric" placeholder="0 ~ <%= MoneyUtil.num(maxLimit) %>">
							<button type="submit" class="btn btn-sm btn-primary">변경</button>
						</form>
					</details>

					<%-- 비밀번호 변경 --%>
					<details class="inline-details">
						<summary class="btn btn-sm">비밀번호 변경</summary>
						<form action="<%= ctx %>/card/pin" method="post" class="pin-form">
							<input type="hidden" name="cardId" value="<%= id %>">
							<label class="sr-only" for="old-<%= id %>">현재 비밀번호</label>
							<input id="old-<%= id %>" type="password" name="oldPin" required inputmode="numeric" pattern="\d{4}" maxlength="4" placeholder="현재" autocomplete="off">
							<label class="sr-only" for="new-<%= id %>">새 비밀번호</label>
							<input id="new-<%= id %>" type="password" name="newPin" required inputmode="numeric" pattern="\d{4}" maxlength="4" placeholder="새 번호" autocomplete="off">
							<label class="sr-only" for="new2-<%= id %>">새 비밀번호 확인</label>
							<input id="new2-<%= id %>" type="password" name="newPin2" required inputmode="numeric" pattern="\d{4}" maxlength="4" placeholder="새 번호 확인" autocomplete="off">
							<button type="submit" class="btn btn-sm btn-primary">변경</button>
						</form>
					</details>

					<%-- 해지 (되돌릴 수 없어서 한 번 더 확인) --%>
					<form action="<%= ctx %>/card/close" method="post" onsubmit="return confirm('<%= h(c.getCardNumber()) %> 카드를 해지할까요? 되돌릴 수 없어요.');">
						<input type="hidden" name="cardId" value="<%= id %>">
						<button type="submit" class="btn btn-sm btn-danger">해지</button>
					</form>
				</div>
<%		} %>
			</article>
<%	} %>
		</div>
<% } %>
	</section>

	<%-- ② 카드 발급 --%>
	<section class="card narrow" style="margin-top:24px" aria-labelledby="issue-title">
		<h2 id="issue-title" class="card-title">카드 발급</h2>
<% if (accounts.isEmpty()) { %>
		<p class="empty">카드를 연결할 계좌가 없어요. <a href="<%= ctx %>/account/open">계좌 만들기</a></p>
<% } else { %>
<%	if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} %>
		<form action="<%= ctx %>/card/issue" method="post">
			<div class="form-field">
				<label for="cd-account">연결 계좌</label>
				<select id="cd-account" name="accountId" required>
<%	for (AccountDTO a : accounts) {
		String aid = String.valueOf(a.getAccountId()); %>
					<option value="<%= aid %>"<%= aid.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> (<%= a.getAccountType().getLabel() %>)</option>
<%	} %>
				</select>
			</div>
			<div class="form-row">
				<div class="form-field">
					<label for="cd-pin">카드 비밀번호</label>
					<input id="cd-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="new-password">
				</div>
				<div class="form-field">
					<label for="cd-pin2">비밀번호 확인</label>
					<input id="cd-pin2" type="password" name="pin2" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="new-password">
				</div>
			</div>
			<div class="form-field">
				<label for="cd-limit">사용 한도 (선택)</label>
				<input id="cd-limit" type="text" name="limit" value="<%= h(limit) %>" inputmode="numeric" placeholder="비워 두면 1,000,000원" aria-describedby="cd-limit-help">
				<p id="cd-limit-help" class="form-help">0원 ~ <%= MoneyUtil.won(maxLimit) %></p>
			</div>
			<button type="submit" class="btn btn-primary btn-block">카드 발급</button>
		</form>
<% } %>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
