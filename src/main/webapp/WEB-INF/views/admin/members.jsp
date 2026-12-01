<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.time.format.DateTimeFormatter, bank.admin.dto.AdminMemberDTO, bank.member.dto.MemberRole, bank.member.dto.MemberStatus, bank.common.util.MoneyUtil" %>
<%--
	회원 관리 (현호작성) - GET /admin/members?q= (AdminController)
	POST /admin/member-status (memberId, status = SUSPENDED | ACTIVE) 정지 · 정지(잠금) 해제 -> 결과는 flash
	컨트롤러가 넘기는 값 : q (검색어), list (AdminMemberDTO - 회원 정보 + 계좌 수 · 잔액 합계, 가입순)
--%>
<% request.setAttribute("pageTitle", "회원 관리"); request.setAttribute("adminMenu", "members"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/admin/adminNav.jspf" %>
<%
	@SuppressWarnings("unchecked")
	List<AdminMemberDTO> list = (List<AdminMemberDTO>) request.getAttribute("list");
	String q = (String) request.getAttribute("q");
	DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">회원 관리</h1>
		<p class="page-desc">정지하면 로그인할 수 없어요. 해제하면 로그인 실패 횟수와 잠금도 같이 풀려요.</p>
	</div>

	<section class="card">
		<form action="<%= ctx %>/admin/members" method="get" class="form-inline" role="search">
			<div class="form-field">
				<label for="mq">아이디·이름 검색</label>
				<input id="mq" type="search" name="q" value="<%= h(q) %>" placeholder="예) hong, 홍길동">
			</div>
			<button type="submit" class="btn btn-primary">검색</button>
<% if (q != null && !q.isBlank()) { %>
			<a class="btn" href="<%= ctx %>/admin/members">전체 보기</a>
<% } %>
		</form>
	</section>

	<section class="card" aria-labelledby="m-title">
		<h2 id="m-title" class="card-title">회원 <%= list.size() %>명</h2>
<% if (list.isEmpty()) { %>
		<p class="empty">검색 결과가 없어요.</p>
<% } else { %>
		<div class="table-wrap">
			<table class="table">
				<caption class="sr-only">회원 목록 (가입순)</caption>
				<thead>
					<tr><th scope="col">아이디</th><th scope="col">이름</th><th scope="col">전화번호</th><th scope="col">권한</th><th scope="col">상태</th>
						<th scope="col">로그인 실패</th><th scope="col" class="num">계좌</th><th scope="col" class="num">잔액 합계</th><th scope="col">가입일</th><th scope="col">관리</th></tr>
				</thead>
				<tbody>
<%	for (AdminMemberDTO m : list) {
		MemberStatus st = m.getMemberStatus();
		String badge = st == MemberStatus.ACTIVE ? "badge-ok" : (st == MemberStatus.WITHDRAWN ? "" : "badge-error");
		boolean manageable = m.getMemberRole() != MemberRole.ADMIN && st != MemberStatus.WITHDRAWN; %>
					<tr<%= st == MemberStatus.WITHDRAWN ? " class=\"closed\"" : "" %>>
						<td><%= h(m.getMemberId()) %></td>
						<td><%= h(m.getMemberName()) %></td>
						<td><%= h(m.getPhone()) %></td>
						<td><%= m.getMemberRole() == MemberRole.ADMIN ? "<span class=\"badge\">관리자</span>" : "회원" %></td>
						<td><span class="badge <%= badge %>"><%= st.getLabel() %></span></td>
						<td><%= m.getLoginFailCnt() %>회</td>
						<td class="num"><%= m.getAccountCount() %>개</td>
						<td class="num"><%= MoneyUtil.won(m.getTotalBalance()) %></td>
						<td><%= m.getJoinedAt() == null ? "-" : m.getJoinedAt().format(dateFormat) %></td>
						<td>
<%		if (manageable) {
			boolean active = st == MemberStatus.ACTIVE; %>
							<form action="<%= ctx %>/admin/member-status" method="post"
								onsubmit="return confirm('<%= h(m.getMemberId()) %> 회원을 <%= active ? "정지" : "해제" %>할까요?');">
								<input type="hidden" name="memberId" value="<%= h(m.getMemberId()) %>">
								<input type="hidden" name="status" value="<%= active ? "SUSPENDED" : "ACTIVE" %>">
								<button type="submit" class="btn btn-sm<%= active ? " btn-danger" : "" %>"><%= active ? "정지" : "해제" %></button>
							</form>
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
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
