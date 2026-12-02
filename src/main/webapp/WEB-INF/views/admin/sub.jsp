<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.LocalDateTime, java.time.format.DateTimeFormatter, bank.common.util.MoneyUtil,
		bank.sub.dto.SubDrawDTO, bank.sub.dto.SubPrizeDTO, bank.sub.dto.DrawStatus" %>
<%--
	청약 회차 관리 (성현작성) - GET /admin/sub[?drawId=] (SubAdminController)
	POST /admin/sub/register (drawName, drawDate, minPaid, winnerCount)   회차 등록 (발표 시각에 추첨 스레드가 자동 추첨)
	POST /admin/sub/cancel (drawId)                                      발표 전 회차 취소
	컨트롤러가 넘기는 값 : draws (전체 회차, 최신순), selectedId·results (회차를 고르면 그 회차의 추첨 결과),
	                      error·drawName·drawDate·minPaid·winnerCount (등록 실패했을 때)
--%>
<% request.setAttribute("pageTitle", "청약 회차"); request.setAttribute("adminMenu", "sub"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/admin/adminNav.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<SubDrawDTO> draws = (List<SubDrawDTO>) request.getAttribute("draws");
	@SuppressWarnings("unchecked")
	List<SubPrizeDTO> results = (List<SubPrizeDTO>) request.getAttribute("results");
	Long selectedId = (Long) request.getAttribute("selectedId");
	String error = (String) request.getAttribute("error");

	// 등록 실패했을 때 다시 채울 값 (처음이면 시연용 기본값 : 2분 뒤 발표, 자격 10만 원, 1명)
	LocalDateTime now = LocalDateTime.now().withNano(0);
	String drawName = (String) request.getAttribute("drawName");
	String drawDate = (String) request.getAttribute("drawDate");
	String minPaid = (String) request.getAttribute("minPaid");
	String winnerCount = (String) request.getAttribute("winnerCount");
	if (drawDate == null) drawDate = now.plusMinutes(2).toString();
	if (minPaid == null) minPaid = "100000";
	if (winnerCount == null) winnerCount = "1";

	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");

	// 고른 회차 (결과 카드 제목용)
	SubDrawDTO selected = null;
	for (SubDrawDTO d : draws) {
		if (selectedId != null && d.getDrawId() == selectedId) selected = d;
	}
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">청약 회차</h1>
		<p class="page-desc">발표 시각이 되면 추첨 스레드가 누적 납입액이 자격 이상인 청약 통장 중에서 당첨자를 무작위로 뽑아요.</p>
	</div>

	<%-- ① 회차 등록 --%>
	<section class="card narrow" aria-labelledby="dr-add">
		<h2 id="dr-add" class="card-title">회차 등록</h2>
<% if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<% } %>
		<form action="<%= ctx %>/admin/sub/register" method="post">
			<div class="form-field">
				<label for="dr-name">회차 이름</label>
				<input id="dr-name" type="text" name="drawName" value="<%= h(drawName) %>" required maxlength="50" placeholder="예) 12월 유한아파트 1차">
			</div>
			<div class="form-field">
				<label for="dr-date">발표 시각</label>
				<input id="dr-date" type="datetime-local" name="drawDate" value="<%= h(drawDate) %>" required min="<%= now %>" step="1" aria-describedby="dr-date-help">
				<p id="dr-date-help" class="form-help">지금부터 10초 이후 (그 시각이 되면 자동으로 추첨해요)</p>
			</div>
			<div class="form-row">
				<div class="form-field">
					<label for="dr-min">당첨 자격 (누적 납입액, 원)</label>
					<input id="dr-min" type="text" name="minPaid" value="<%= h(minPaid) %>" required inputmode="numeric" aria-describedby="dr-min-help">
					<p id="dr-min-help" class="form-help">시연 : 월 10만 원이면 1분마다 10만 원씩 쌓여요</p>
				</div>
				<div class="form-field">
					<label for="dr-count">당첨자 수</label>
					<input id="dr-count" type="number" name="winnerCount" value="<%= h(winnerCount) %>" required min="1" max="999">
				</div>
			</div>
			<button type="submit" class="btn btn-primary">등록</button>
		</form>
	</section>

	<%-- ② 회차 목록 --%>
	<section class="card" aria-labelledby="dr-list">
		<h2 id="dr-list" class="card-title">회차 <%= draws.size() %>건</h2>
<% if (draws.isEmpty()) { %>
		<p class="empty">등록된 회차가 없어요.</p>
<% } else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">청약 회차 목록 (최신순)</caption>
				<thead>
					<tr><th scope="col">번호</th><th scope="col">회차</th><th scope="col">발표 시각</th><th scope="col" class="num">자격</th>
						<th scope="col" class="num">당첨자 수</th><th scope="col">상태</th><th scope="col">관리</th></tr>
				</thead>
				<tbody>
<%	for (SubDrawDTO d : draws) {
		String badge = d.getStatus() == DrawStatus.WAITING ? "badge-warn"
				: d.getStatus() == DrawStatus.COMPLETED ? "badge-ok" : ""; %>
					<tr<%= d.getStatus() == DrawStatus.CANCELLED ? " class=\"closed\"" : "" %>>
						<td><%= d.getDrawId() %></td>
						<td><%= h(d.getDrawName()) %></td>
						<td><%= d.getDrawDate().format(timeFormat) %></td>
						<td class="num"><%= MoneyUtil.won(d.getMinPaid()) %></td>
						<td class="num"><%= d.getWinnerCount() %>명</td>
						<td><span class="badge <%= badge %>"><%= d.getStatus().getLabel() %></span></td>
						<td>
<%		if (d.isWaiting()) { %>
							<form action="<%= ctx %>/admin/sub/cancel" method="post" onsubmit="return confirm('이 회차를 취소할까요?');">
								<input type="hidden" name="drawId" value="<%= d.getDrawId() %>">
								<button type="submit" class="btn btn-sm">취소</button>
							</form>
<%		} else if (d.getStatus() == DrawStatus.COMPLETED) { %>
							<a class="btn btn-sm btn-line" href="<%= ctx %>/admin/sub?drawId=<%= d.getDrawId() %>#dr-result">결과 보기</a>
<%		} else { %>
							-
<%		} %>
						</td>
					</tr>
<%	} %>
				</tbody>
			</table>
		</div>
<% } %>
	</section>

<% if (selectedId != null && results != null) {
	int winners = 0;
	for (SubPrizeDTO r : results) {
		if (r.isWinner()) winners++;
	} %>
	<%-- ③ 고른 회차의 추첨 결과 (당첨자 먼저) --%>
	<section class="card" aria-labelledby="dr-result">
		<h2 id="dr-result" class="card-title">
			<%= selected == null ? "회차 " + selectedId : h(selected.getDrawName()) %> 추첨 결과 · 후보 <%= results.size() %>명 / 당첨 <%= winners %>명
		</h2>
<%	if (results.isEmpty()) { %>
		<p class="empty">자격을 채운 청약 통장이 없어 추첨 대상이 없었어요.</p>
<%	} else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">추첨 결과 (당첨자 먼저)</caption>
				<thead>
					<tr><th scope="col">회원</th><th scope="col">청약 계좌</th><th scope="col" class="num">자격</th><th scope="col">발표 시각</th><th scope="col">결과</th></tr>
				</thead>
				<tbody>
<%		for (SubPrizeDTO r : results) { %>
					<tr>
						<td><%= h(r.getMemberId()) %></td>
						<td><%= h(r.getSubAccountNumber()) %></td>
						<td class="num"><%= MoneyUtil.won(r.getWinCondition()) %></td>
						<td><%= r.getPrizeDate() == null ? "-" : r.getPrizeDate().format(timeFormat) %></td>
						<td><span class="badge <%= r.isWinner() ? "badge-ok" : "" %>"><%= r.isWinner() ? "당첨" : "낙첨" %></span></td>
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