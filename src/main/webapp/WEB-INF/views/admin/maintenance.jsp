<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.LocalDateTime, java.time.format.DateTimeFormatter, bank.maintenance.dto.MaintenanceDTO, bank.maintenance.dto.MaintenanceStatus" %>
<%--
	점검 일정 (현호작성) - GET /admin/maintenance (MaintenanceController)
	POST /admin/maintenance/add (startTime, endTime, description)  점검 등록
	POST /admin/maintenance/end (maintenanceId)                     지금 바로 종료
	POST /admin/maintenance/delete (maintenanceId)                  예정 점검 삭제
	컨트롤러가 넘기는 값 : list (점검 일정, 최신순), error·startTime·endTime·description (등록 실패했을 때)
	점검 중에는 MaintenanceFilter 가 돈이 움직이는 요청을 막고, 스케줄러 작업도 쉰다
--%>
<% request.setAttribute("pageTitle", "점검 일정"); request.setAttribute("adminMenu", "maintenance"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/admin/adminNav.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<MaintenanceDTO> list = (List<MaintenanceDTO>) request.getAttribute("list");
	String error = (String) request.getAttribute("error");
	String description = (String) request.getAttribute("description");

	// 입력칸 기본값 : 1분 뒤 ~ 11분 뒤 (초 단위까지 고를 수 있게 step="1")
	LocalDateTime now = LocalDateTime.now().withNano(0);
	String startTime = (String) request.getAttribute("startTime");
	String endTime = (String) request.getAttribute("endTime");
	if (startTime == null) startTime = now.plusMinutes(1).toString();
	if (endTime == null) endTime = now.plusMinutes(11).toString();

	DateTimeFormatter timeFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">점검 일정</h1>
		<p class="page-desc">점검 중에는 회원의 입금·출금·이체 등 거래가 막히고 화면 맨 위에 안내가 떠요. 시작 30분 전부터 예고도 떠요.</p>
	</div>

	<section class="card narrow" aria-labelledby="mt-add">
		<h2 id="mt-add" class="card-title">점검 등록</h2>
<% if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<% } %>
		<form action="<%= ctx %>/admin/maintenance/add" method="post">
			<div class="form-row">
				<div class="form-field">
					<label for="mt-start">시작</label>
					<input id="mt-start" type="datetime-local" name="startTime" value="<%= h(startTime) %>" required step="1">
				</div>
				<div class="form-field">
					<label for="mt-end">끝</label>
					<input id="mt-end" type="datetime-local" name="endTime" value="<%= h(endTime) %>" required step="1">
				</div>
			</div>
			<div class="form-field">
				<label for="mt-desc">점검 내용 (선택)</label>
				<input id="mt-desc" type="text" name="description" value="<%= h(description) %>" maxlength="60" placeholder="예) 서버 정기 점검">
			</div>
			<button type="submit" class="btn btn-primary">등록</button>
		</form>
	</section>

	<section class="card" aria-labelledby="mt-list">
		<h2 id="mt-list" class="card-title">점검 일정 <%= list.size() %>건</h2>
<% if (list.isEmpty()) { %>
		<p class="empty">등록한 점검이 없어요.</p>
<% } else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">점검 일정 (최신순)</caption>
				<thead>
					<tr><th scope="col">시작</th><th scope="col">끝</th><th scope="col">내용</th><th scope="col">상태</th><th scope="col">관리</th></tr>
				</thead>
				<tbody>
<%	for (MaintenanceDTO m : list) {
		MaintenanceStatus st = m.getStatus();
		String badge = st == MaintenanceStatus.RUNNING ? "badge-error" : (st == MaintenanceStatus.SCHEDULED ? "badge-warn" : ""); %>
					<tr<%= st == MaintenanceStatus.COMPLETED ? " class=\"closed\"" : "" %>>
						<td><%= m.getStartTime().format(timeFormat) %></td>
						<td><%= m.getEndTime().format(timeFormat) %></td>
						<td class="wrap"><%= m.getDescription() == null ? "-" : h(m.getDescription()) %></td>
						<td><span class="badge <%= badge %>"><%= st.getLabel() %></span></td>
						<td>
<%		if (st != MaintenanceStatus.COMPLETED) { %>
							<form action="<%= ctx %>/admin/maintenance/end" method="post" style="display:inline">
								<input type="hidden" name="maintenanceId" value="<%= m.getMaintenanceId() %>">
								<button type="submit" class="btn btn-sm">지금 종료</button>
							</form>
<%		} %>
<%		if (st == MaintenanceStatus.SCHEDULED) { %>
							<form action="<%= ctx %>/admin/maintenance/delete" method="post" style="display:inline" onsubmit="return confirm('이 점검 일정을 삭제할까요?');">
								<input type="hidden" name="maintenanceId" value="<%= m.getMaintenanceId() %>">
								<button type="submit" class="btn btn-sm btn-danger">삭제</button>
							</form>
<%		} %>
<%		if (st == MaintenanceStatus.COMPLETED) { %>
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
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
