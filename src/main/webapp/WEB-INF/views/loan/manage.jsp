<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.math.BigDecimal, java.time.format.DateTimeFormatter, bank.account.dto.AccountDTO,
		bank.common.util.MoneyUtil, bank.loan.dto.LoanDTO, bank.loan.dto.LoanPaymentDTO, bank.loan.dto.LoanStatus,
		bank.loan.service.LoanService" %>
<%--
	대출 (성현작성) - GET /loan?tab=list|apply[&loanId=] (LoanController)
	GET  /loan/progress?loanId=                         심사 진행률 JSON (진행 바가 1초마다 호출)
	POST /loan/apply (accountId, pin, amount)           대출 신청 (심사 스레드가 약 10초 동안 단계별 심사)
	POST /loan/repay (loanId, pin, amount)              원금 상환 (일부·전액)
	컨트롤러가 넘기는 값 : tab, loans (내 대출, 심사 중이면 progress 포함), accounts (원화 계좌),
	                      selectedId·payments (대출을 고르면 그 대출의 이자 납부 내역), error, accountId·amount (신청 실패했을 때 입력값)
	이자 차감·연체·만기 자동 상환은 이자 스케줄러가 1개월(시연 60초)마다 처리
--%>
<% request.setAttribute("pageTitle", "대출"); request.setAttribute("menu", "loan"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<LoanDTO> loans = (List<LoanDTO>) request.getAttribute("loans");
	@SuppressWarnings("unchecked")
	List<AccountDTO> accounts = (List<AccountDTO>) request.getAttribute("accounts");
	@SuppressWarnings("unchecked")
	List<LoanPaymentDTO> payments = (List<LoanPaymentDTO>) request.getAttribute("payments");
	Long selectedId = (Long) request.getAttribute("selectedId");
	boolean listTab = !"apply".equals(request.getAttribute("tab"));
	String error = (String) request.getAttribute("error");

	// 신청 실패했을 때 다시 채울 값
	String pickedId = (String) request.getAttribute("accountId");
	String amount = (String) request.getAttribute("amount");

	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");

	// 심사 중인 대출이 있으면 진행 바 스크립트를 켬
	boolean hasWaiting = false;
	for (LoanDTO l : loans) {
		if (l.isWaiting()) hasWaiting = true;
	}
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">대출</h1>
		<p class="page-desc">신청하면 단계별 심사(약 10초)가 진행돼요. 승인되면 대출금이 바로 입금되고, 매달 이자가 같은 계좌에서 빠져나가요.</p>
	</div>

	<nav class="tabs" aria-label="내 대출 · 대출 신청 선택">
		<a href="<%= ctx %>/loan?tab=list"<%= listTab ? " class=\"on\" aria-current=\"page\"" : "" %>>내 대출</a>
		<a href="<%= ctx %>/loan?tab=apply"<%= listTab ? "" : " class=\"on\" aria-current=\"page\"" %>>대출 신청</a>
	</nav>

<% if (listTab) { %>
<%	if (error != null) { %>
	<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} %>
	<%-- ① 내 대출 --%>
	<section class="card" aria-labelledby="loan-title">
		<h2 id="loan-title" class="card-title">내 대출 <%= loans.size() %>건</h2>
<%	if (loans.isEmpty()) { %>
		<div class="empty">
			<p>대출 내역이 없어요.</p>
			<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/loan?tab=apply">대출 신청하기</a></p>
		</div>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">내 대출 목록 (최신순)</caption>
				<thead>
					<tr><th scope="col">신청 시각</th><th scope="col">계좌</th><th scope="col" class="num">대출금</th><th scope="col" class="num">남은 원금</th>
						<th scope="col" class="num">연 이율</th><th scope="col">다음 이자 · 만기</th><th scope="col">상태</th><th scope="col">관리</th></tr>
				</thead>
				<tbody>
<%		for (LoanDTO l : loans) {
			String badge = l.isWaiting() ? "badge-warn"
					: l.isOverdue() ? "badge-error"
					: l.isApproved() ? "badge-ok"
					: l.getStatus() == LoanStatus.REJECT ? "badge-error" : ""; %>
					<tr<%= l.getStatus() == LoanStatus.REPAID || l.getStatus() == LoanStatus.REJECT ? " class=\"closed\"" : "" %>>
						<td><%= l.getAppliedAt().format(timeFormat) %></td>
						<td><%= h(l.getAccountNumber()) %></td>
						<td class="num money"><%= MoneyUtil.won(l.getOriginalAmount()) %></td>
						<td class="num money"><%= MoneyUtil.won(l.getRemainingAmount()) %></td>
						<td class="num"><%= l.isWaiting() ? "심사 중" : l.getInterestRate().toPlainString() + "%" %></td>
						<td>
<%			if (l.isApproved()) { %>
							<%= l.getNextInterestAt() == null ? "-" : l.getNextInterestAt().format(timeFormat) %>
							<span class="form-help">만기 <%= l.getDueDate().format(timeFormat) %></span>
<%			} else { %>
							-
<%			} %>
						</td>
						<td>
							<span class="badge <%= badge %>"><%= l.getStatus().getLabel() %></span>
<%			if (l.isOverdue()) { %>
							<span class="form-help text-error">연체 <%= l.getOverdueCount() %>회</span>
<%			} %>
<%			if (l.isWaiting()) { %>
							<%-- 심사 진행 바 (아래 스크립트가 1초마다 /loan/progress 로 갱신) --%>
							<div class="loan-progress" data-loan-id="<%= l.getLoanId() %>" style="margin-top:6px; min-width:140px">
								<div class="bar-track" role="progressbar" aria-valuemin="0" aria-valuemax="100" aria-valuenow="<%= l.getProgress() %>">
									<span class="bar-fill" style="width:<%= l.getProgress() %>%"></span>
								</div>
								<span class="form-help loan-progress-text"><%= l.getProgress() %>%</span>
							</div>
<%			} %>
<%			if (l.getRejectReason() != null) { %>
							<span class="form-help"><%= h(l.getRejectReason()) %></span>
<%			} %>
						</td>
						<td>
<%			if (l.isApproved()) { %>
							<details class="inline-details">
								<summary class="btn btn-sm">상환</summary>
								<form action="<%= ctx %>/loan/repay" method="post" class="form-inline"
									onsubmit="return confirm('입력한 금액만큼 원금을 상환할까요?');">
									<input type="hidden" name="loanId" value="<%= l.getLoanId() %>">
									<label class="sr-only" for="repay-amount-<%= l.getLoanId() %>">상환 금액</label>
									<input id="repay-amount-<%= l.getLoanId() %>" type="text" name="amount" required inputmode="numeric"
										value="<%= l.getRemainingAmount().setScale(0).toPlainString() %>" placeholder="상환 금액" autocomplete="off">
									<label class="sr-only" for="repay-pin-<%= l.getLoanId() %>">계좌 비밀번호</label>
									<input id="repay-pin-<%= l.getLoanId() %>" type="password" name="pin" required inputmode="numeric"
										pattern="\d{4}" maxlength="4" placeholder="비밀번호" autocomplete="off">
									<button type="submit" class="btn btn-sm btn-primary">상환</button>
								</form>
							</details>
<%			} %>
<%			if (!l.isWaiting() && l.getStatus() != LoanStatus.REJECT) { %>
							<a class="btn btn-sm btn-line" href="<%= ctx %>/loan?loanId=<%= l.getLoanId() %>#pay-title">이자 내역</a>
<%			} %>
						</td>
					</tr>
<%		} %>
				</tbody>
			</table>
		</div>
<%	} %>
	</section>

<%	if (selectedId != null && payments != null) {
		BigDecimal totalInterest = BigDecimal.ZERO;
		for (LoanPaymentDTO p : payments) {
			totalInterest = totalInterest.add(p.getInterestAmount());
		} %>
	<%-- ② 고른 대출의 이자 납부 내역 --%>
	<section class="card" aria-labelledby="pay-title">
		<h2 id="pay-title" class="card-title">이자 납부 내역 <%= payments.size() %>회 · 합계 <%= MoneyUtil.won(totalInterest) %></h2>
<%		if (payments.isEmpty()) { %>
		<p class="empty">아직 낸 이자가 없어요. (첫 이자는 승인 1개월 뒤)</p>
<%		} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">이자 납부 내역 (최신순)</caption>
				<thead>
					<tr><th scope="col">납부 시각</th><th scope="col" class="num">이자</th></tr>
				</thead>
				<tbody>
<%			for (LoanPaymentDTO p : payments) { %>
					<tr>
						<td><%= p.getPaymentDate().format(timeFormat) %></td>
						<td class="num money minus">-<%= MoneyUtil.won(p.getInterestAmount()) %></td>
					</tr>
<%			} %>
				</tbody>
			</table>
		</div>
<%		} %>
	</section>
<%	} %>
<% } else { %>
	<%-- ③ 대출 신청 --%>
	<section class="card narrow" aria-labelledby="apply-title">
		<h2 id="apply-title" class="card-title">대출 신청</h2>
<%	if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<%	} %>
<%	if (accounts.isEmpty()) { %>
		<div class="empty">
			<p>대출금을 받을 원화 계좌가 없어요.</p>
			<p style="margin-top:12px"><a class="btn btn-primary" href="<%= ctx %>/account/open">계좌 만들기</a></p>
		</div>
<%	} else { %>
		<ul class="form-help" style="margin-bottom:16px">
			<li>· 금액 100만 ~ 5,000만 원 (만 원 단위) · 기간 <%= LoanService.LOAN_MONTHS %>개월 고정 (시연 1개월 = 60초)</li>
			<li>· 연 이율 4.5% (2,000만 원 초과 시 5.0%) · 이자는 매달 남은 원금 기준으로 같은 계좌에서 빠져나가요</li>
			<li>· 진행 중인 대출은 1인 1건 · 만기에는 남은 원금이 자동 상환돼요</li>
		</ul>
		<form action="<%= ctx %>/loan/apply" method="post">
			<div class="form-field">
				<label for="ln-account">대출금 입금 · 이자 출금 계좌</label>
				<select id="ln-account" name="accountId" required>
<%		for (AccountDTO a : accounts) {
			String id = String.valueOf(a.getAccountId()); %>
					<option value="<%= id %>"<%= id.equals(pickedId) ? " selected" : "" %>><%= h(a.getAccountNumber()) %> · 잔액 <%= MoneyUtil.won(a.getBalance()) %></option>
<%		} %>
				</select>
			</div>
			<div class="form-field">
				<label for="ln-amount">대출 금액 (원)</label>
				<input id="ln-amount" type="text" name="amount" value="<%= h(amount) %>" required inputmode="numeric" placeholder="예) 10,000,000" autocomplete="off">
			</div>
			<div class="form-field">
				<label for="ln-pin">계좌 비밀번호</label>
				<input id="ln-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="off">
			</div>
			<button type="submit" class="btn btn-primary btn-block">대출 신청</button>
		</form>
<%	} %>
	</section>
<% } %>
</div>

<% if (listTab && hasWaiting) { %>
<script>
	// 심사 진행 바 : 1초마다 /loan/progress 로 진행률을 받아 막대를 채우고, 심사가 끝나면 새로고침해서 결과를 보여 줌
	(function () {
		var ctx = document.body.getAttribute("data-ctx") || "";
		var steps = ["신청 접수", "신용 조회", "소득 확인", "한도 산정", "최종 결정"];   // LoanReviewJob 단계와 같은 순서

		document.querySelectorAll(".loan-progress").forEach(function (box) {
			var loanId = box.getAttribute("data-loan-id");
			var track = box.querySelector(".bar-track");
			var fill = box.querySelector(".bar-fill");
			var text = box.querySelector(".loan-progress-text");

			var timer = setInterval(function () {
				fetch(ctx + "/loan/progress?loanId=" + encodeURIComponent(loanId))
					.then(function (res) { return res.ok ? res.json() : null; })
					.then(function (data) {
						if (!data) return;
						// 심사 끝 (승인·거절) -> 새로고침해서 이율·거절 사유 표시
						if (data.status !== "WAIT") {
							clearInterval(timer);
							location.reload();
							return;
						}
						var p = data.progress;
						var step = steps[Math.min(Math.floor(p / 20), steps.length - 1)];
						fill.style.width = p + "%";
						track.setAttribute("aria-valuenow", p);
						text.textContent = p + "% · " + (p >= 100 ? "결과 반영 중" : step + " 중");
					})
					.catch(function () { /* 네트워크 오류는 다음 확인 때 다시 */ });
			}, 1000);
		});
	})();
</script>
<% } %>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>