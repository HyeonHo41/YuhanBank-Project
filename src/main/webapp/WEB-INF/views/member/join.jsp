<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" import="bank.member.dto.MemberDTO, java.time.LocalDate" %>
<%--
	회원가입 (현호작성) - GET /member/join 화면, POST /member/join 처리 (MemberController)
	컨트롤러가 넘기는 값 (가입 실패했을 때) : error (메시지), member (MemberDTO, 입력했던 값 / 비밀번호는 비어 있음)
	입력 규칙은 MemberService.validateJoin 과 같게 안내한다
--%>
<% request.setAttribute("pageTitle", "회원가입"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	String error = (String) request.getAttribute("error");
	MemberDTO member = (MemberDTO) request.getAttribute("member");
	if (member == null) member = new MemberDTO();
	String birth = (member.getBirthDate() == null) ? "" : member.getBirthDate().toString();
%>

<div class="inner auth-wrap">
	<div class="auth-card wide">
		<h1 class="auth-title">회원가입</h1>
		<p class="auth-desc"><span class="req">*</span> 표시는 꼭 입력해 주세요.</p>

<% if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<% } %>

		<form action="<%= ctx %>/member/join" method="post">
			<div class="form-field">
				<label for="join-id">아이디 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
				<input id="join-id" type="text" name="memberId" value="<%= h(member.getMemberId()) %>" required
					minlength="4" maxlength="20" pattern="[a-z0-9]{4,20}" autocomplete="username" autocapitalize="off"
					aria-describedby="join-id-help">
				<p id="join-id-help" class="form-help">영문 소문자와 숫자 4~20자</p>
			</div>

			<div class="form-row">
				<div class="form-field">
					<label for="join-pw">비밀번호 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
					<input id="join-pw" type="password" name="memberPw" required minlength="8" maxlength="20"
						autocomplete="new-password" aria-describedby="join-pw-help">
				</div>
				<div class="form-field">
					<label for="join-pw2">비밀번호 확인 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
					<input id="join-pw2" type="password" name="memberPw2" required minlength="8" maxlength="20" autocomplete="new-password">
				</div>
			</div>
			<p id="join-pw-help" class="form-help">영문과 숫자를 함께 넣어 8~20자</p>

			<div class="form-row">
				<div class="form-field">
					<label for="join-name">이름 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
					<input id="join-name" type="text" name="memberName" value="<%= h(member.getMemberName()) %>" required maxlength="30" autocomplete="name">
				</div>
				<div class="form-field">
					<label for="join-birth">생년월일 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
					<input id="join-birth" type="date" name="birthDate" value="<%= birth %>" required max="<%= LocalDate.now() %>" autocomplete="bday">
				</div>
			</div>

			<div class="form-field">
				<label for="join-phone">전화번호 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
				<input id="join-phone" type="tel" name="phone" value="<%= h(member.getPhone()) %>" required
					pattern="010-\d{4}-\d{4}" maxlength="13" placeholder="010-1234-5678" autocomplete="tel" aria-describedby="join-phone-help">
				<p id="join-phone-help" class="form-help">010-1234-5678 형식</p>
			</div>

			<div class="form-field">
				<label for="join-email">이메일 (선택)</label>
				<input id="join-email" type="email" name="email" value="<%= h(member.getEmail()) %>" maxlength="100" autocomplete="email">
			</div>

			<button type="submit" class="btn btn-primary btn-block">가입하기</button>
		</form>

		<p class="auth-links">
			<span>이미 회원이신가요?</span>
			<a href="<%= ctx %>/member/login">로그인</a>
		</p>
	</div>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
