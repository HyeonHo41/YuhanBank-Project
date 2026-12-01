<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%--
	로그인 (현호작성) - GET /member/login 화면, POST /member/login 처리 (MemberController)
	컨트롤러가 넘기는 값 : error (실패 메시지), memberId (입력했던 아이디)
	회원가입 직후에는 ?joined=1 로 들어온다 (탈퇴·자동 로그아웃 안내는 header.jspf 의 flash 로 나옴)
--%>
<% request.setAttribute("pageTitle", "로그인"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	String error = (String) request.getAttribute("error");
	String inputId = (String) request.getAttribute("memberId");
	boolean joined = "1".equals(request.getParameter("joined"));
%>

<div class="inner auth-wrap">
	<div class="auth-card">
		<h1 class="auth-title">로그인</h1>
		<p class="auth-desc">YuhanBank 인터넷뱅킹에 오신 것을 환영합니다.</p>

<% if (joined) { %>
		<p class="flash flash-ok" role="status">회원가입이 끝났어요. 가입한 아이디로 로그인해 주세요.</p>
<% } %>
<% if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<% } %>

		<form action="<%= ctx %>/member/login" method="post">
			<div class="form-field">
				<label for="login-id">아이디</label>
				<input id="login-id" type="text" name="memberId" value="<%= h(inputId) %>" required
					maxlength="20" autocomplete="username" autocapitalize="off"<%= error == null ? " autofocus" : "" %>>
			</div>
			<div class="form-field">
				<label for="login-pw">비밀번호</label>
				<input id="login-pw" type="password" name="memberPw" required maxlength="20" autocomplete="current-password"<%= error != null ? " autofocus" : "" %>>
				<p class="form-help">비밀번호를 5번 틀리면 계정이 잠깐 잠겨요.</p>
			</div>
			<button type="submit" class="btn btn-primary btn-block">로그인</button>
		</form>

		<p class="auth-links">
			<span>아직 회원이 아니신가요?</span>
			<a href="<%= ctx %>/member/join">회원가입</a>
		</p>
	</div>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
