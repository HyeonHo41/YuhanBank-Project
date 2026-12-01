<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" import="bank.member.dto.MemberDTO, java.time.LocalDate, java.time.format.DateTimeFormatter" %>
<%--
	내 정보 (현호작성) - GET /member/mypage 화면 (MemberController)
	POST /member/update 정보 수정, POST /member/password 비밀번호 변경, POST /member/withdraw 회원 탈퇴
	컨트롤러가 넘기는 값 : member (MemberDTO, 비밀번호 해시는 비어 있음),
	                      error (정보 수정 실패), pwError (비밀번호 변경 실패), withdrawError (탈퇴 실패)
	수정·변경 성공 후에는 ?updated=1 / ?pwChanged=1 로 들어온다
--%>
<% request.setAttribute("pageTitle", "내 정보"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	MemberDTO member = (MemberDTO) request.getAttribute("member");
	if (member == null) member = new MemberDTO();
	String error = (String) request.getAttribute("error");
	String pwError = (String) request.getAttribute("pwError");
	String withdrawError = (String) request.getAttribute("withdrawError");
	boolean updated = "1".equals(request.getParameter("updated"));
	boolean pwChanged = "1".equals(request.getParameter("pwChanged"));

	String birth = (member.getBirthDate() == null) ? "" : member.getBirthDate().toString();
	String joinedAt = (member.getJoinedAt() == null) ? "-" : member.getJoinedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">내 정보</h1>
		<p class="page-desc">아이디 <strong><%= h(loginUser.getMemberId()) %></strong> · 가입일 <%= joinedAt %></p>
	</div>

	<%-- ① 정보 수정 --%>
	<section class="card" aria-labelledby="info-title">
		<h2 id="info-title" class="card-title">정보 수정</h2>
<% if (updated) { %>
		<p class="flash flash-ok" role="status">내 정보를 수정했어요.</p>
<% } %>
<% if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<% } %>
		<form action="<%= ctx %>/member/update" method="post">
			<div class="form-row">
				<div class="form-field">
					<label for="my-name">이름 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
					<input id="my-name" type="text" name="memberName" value="<%= h(member.getMemberName()) %>" required maxlength="30" autocomplete="name">
				</div>
				<div class="form-field">
					<label for="my-birth">생년월일 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
					<input id="my-birth" type="date" name="birthDate" value="<%= birth %>" required max="<%= LocalDate.now() %>">
				</div>
			</div>
			<div class="form-row">
				<div class="form-field">
					<label for="my-phone">전화번호 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
					<input id="my-phone" type="tel" name="phone" value="<%= h(member.getPhone()) %>" required
						pattern="010-\d{4}-\d{4}" maxlength="13" placeholder="010-1234-5678" autocomplete="tel">
				</div>
				<div class="form-field">
					<label for="my-email">이메일 (선택)</label>
					<input id="my-email" type="email" name="email" value="<%= h(member.getEmail()) %>" maxlength="100" autocomplete="email">
				</div>
			</div>
			<button type="submit" class="btn btn-primary">저장</button>
		</form>
	</section>

	<%-- ② 비밀번호 변경 --%>
	<section class="card" aria-labelledby="pw-title">
		<h2 id="pw-title" class="card-title">비밀번호 변경</h2>
<% if (pwChanged) { %>
		<p class="flash flash-ok" role="status">비밀번호를 바꿨어요.</p>
<% } %>
<% if (pwError != null) { %>
		<p class="flash flash-error" role="alert"><%= h(pwError) %></p>
<% } %>
		<form action="<%= ctx %>/member/password" method="post">
			<div class="form-field">
				<label for="pw-current">현재 비밀번호</label>
				<input id="pw-current" type="password" name="currentPw" required maxlength="20" autocomplete="current-password">
			</div>
			<div class="form-row">
				<div class="form-field">
					<label for="pw-new">새 비밀번호</label>
					<input id="pw-new" type="password" name="newPw" required minlength="8" maxlength="20" autocomplete="new-password" aria-describedby="pw-help">
				</div>
				<div class="form-field">
					<label for="pw-new2">새 비밀번호 확인</label>
					<input id="pw-new2" type="password" name="newPw2" required minlength="8" maxlength="20" autocomplete="new-password">
				</div>
			</div>
			<p id="pw-help" class="form-help">영문과 숫자를 함께 넣어 8~20자</p>
			<button type="submit" class="btn btn-primary">비밀번호 변경</button>
		</form>
	</section>

	<%-- ③ 회원 탈퇴 (남은 잔액·상품이 있으면 서비스가 막고 안내) --%>
	<section class="card" aria-labelledby="out-title">
		<h2 id="out-title" class="card-title">회원 탈퇴</h2>
		<p class="form-help">계좌 잔액, 진행 중인 적금·예금·대출·자동이체가 모두 정리되어야 탈퇴할 수 있어요. 탈퇴하면 남은 계좌와 카드는 모두 해지돼요.</p>
<% if (withdrawError != null) { %>
		<p class="flash flash-error" role="alert"><%= h(withdrawError) %></p>
<% } %>
		<form action="<%= ctx %>/member/withdraw" method="post">
			<div class="form-row">
				<div class="form-field">
					<label for="out-pw">비밀번호</label>
					<input id="out-pw" type="password" name="memberPw" required maxlength="20" autocomplete="current-password">
				</div>
				<div class="form-field">
					<label for="out-otp">인증번호 (OTP)</label>
					<div class="form-inline">
						<input id="out-otp" type="text" name="otp" required inputmode="numeric" pattern="\d{6}" maxlength="6" autocomplete="one-time-code" aria-describedby="otp-msg">
						<button type="button" class="btn btn-line" data-otp-purpose="WITHDRAW" data-otp-target="otp-msg">인증번호 받기</button>
					</div>
					<p id="otp-msg" class="otp-msg" aria-live="polite"></p>
				</div>
			</div>
			<button type="submit" class="btn btn-danger" onclick="return confirm('정말 탈퇴할까요? 되돌릴 수 없어요.');">탈퇴하기</button>
		</form>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
