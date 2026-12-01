<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.format.DateTimeFormatter, bank.security.dto.SuspiciousLogDTO, bank.security.service.SuspiciousWatcher, bank.common.util.MoneyUtil, bank.common.scheduler.TimeConfig" %>
<%--
	이상 거래 (현호작성) - GET /admin/suspicious (AdminController)
	POST /admin/suspicious-check (logId) 확인 처리 (확인한 관리자 · 시각 기록)
	컨트롤러가 넘기는 값 : list (SuspiciousLogDTO, 확인 안 한 것 먼저 · 최신순)
	기록은 감시 스레드(SuspiciousWatcher)가 10초마다 최근 600초 거래를 검사해서 남김
--%>
<% request.setAttribute("pageTitle", "이상 거래"); request.setAttribute("adminMenu", "suspicious"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/admin/adminNav.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<SuspiciousLogDTO> list = (List<SuspiciousLogDTO>) request.getAttribute("list");
	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">이상 거래</h1>
		<p class="page-desc">
			감시 기준 : 최근 <%= TimeConfig.SUSPICIOUS_WINDOW_SECONDS %>초 안에 <%= MoneyUtil.won(SuspiciousWatcher.LARGE_AMOUNT) %> 이상 출금 <%= SuspiciousWatcher.LARGE_COUNT %>회 이상,
			또는 <%= MoneyUtil.won(SuspiciousWatcher.LARGE_GIFT) %> 이상 증여
		</p>
	</div>

	<section class="card">
<% if (list.isEmpty()) { %>
		<p class="empty">감지된 이상 거래가 없어요.</p>
<% } else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">이상 거래 기록 (확인 안 한 것 먼저)</caption>
				<thead>
					<tr><th scope="col">감지 시각</th><th scope="col">회원</th><th scope="col">계좌</th><th scope="col">유형</th><th scope="col">내용</th>
						<th scope="col" class="num">합계</th><th scope="col">확인</th></tr>
				</thead>
				<tbody>
<%	for (SuspiciousLogDTO l : list) { %>
					<tr<%= l.isChecked() ? " class=\"closed\"" : "" %>>
						<td><%= l.getDetectedAt().format(timeFormat) %></td>
						<td><%= h(l.getMemberId()) %></td>
						<td><%= h(l.getAccountNumber()) %></td>
						<td><span class="badge <%= l.isChecked() ? "" : "badge-error" %>"><%= l.getDetectType().getLabel() %></span></td>
						<td class="wrap"><%= h(l.getReason()) %></td>
						<td class="num"><%= MoneyUtil.won(l.getTotalAmount()) %></td>
						<td>
<%		if (l.isChecked()) { %>
							<span class="form-help"><%= h(l.getCheckedBy()) %> · <%= l.getCheckedAt().format(timeFormat) %></span>
<%		} else { %>
							<form action="<%= ctx %>/admin/suspicious-check" method="post">
								<input type="hidden" name="logId" value="<%= l.getLogId() %>">
								<button type="submit" class="btn btn-sm btn-primary">확인</button>
							</form>
<%		} %>
						</td>
					</tr>
<%	} %>
				</tbody>
			</table>
		</div>
<% } %>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
