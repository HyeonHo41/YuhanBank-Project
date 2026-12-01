<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%--
	계좌 개설 (현호작성) - GET /account/open 화면, POST /account/open 처리 (AccountController)
	컨트롤러가 넘기는 값 (실패했을 때) : error, type (고른 종류), initial (초기 입금액) / 비밀번호는 다시 채우지 않음
	성공하면 계좌 조회 화면으로 가서 flash 로 새 계좌번호를 보여 준다
--%>
<% request.setAttribute("pageTitle", "계좌 개설"); request.setAttribute("menu", "account"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%
	String error = (String) request.getAttribute("error");
	String type = (String) request.getAttribute("type");
	if (type == null) type = "CHECKING";
	String initial = (String) request.getAttribute("initial");
%>

<div class="inner auth-wrap">
	<div class="auth-card wide">
		<h1 class="auth-title">계좌 개설</h1>
		<p class="auth-desc">입출금·저축 계좌를 만들 수 있어요. 외화 계좌와 청약 통장은 각 메뉴에서 만들어요.</p>

<% if (error != null) { %>
		<p class="flash flash-error" role="alert"><%= h(error) %></p>
<% } %>

		<form action="<%= ctx %>/account/open" method="post">
			<fieldset class="form-field choice-group">
				<legend>계좌 종류 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></legend>
				<label class="choice">
					<input type="radio" name="type" value="CHECKING"<%= "CHECKING".equals(type) ? " checked" : "" %>>
					<span><strong>입출금</strong> 자유롭게 넣고 빼는 기본 계좌</span>
				</label>
				<label class="choice">
					<input type="radio" name="type" value="SAVINGS"<%= "SAVINGS".equals(type) ? " checked" : "" %>>
					<span><strong>저축</strong> 모아 두는 용도의 계좌</span>
				</label>
			</fieldset>

			<div class="form-row">
				<div class="form-field">
					<label for="open-pin">계좌 비밀번호 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
					<input id="open-pin" type="password" name="pin" required inputmode="numeric" pattern="\d{4}" maxlength="4"
						autocomplete="new-password" aria-describedby="open-pin-help">
				</div>
				<div class="form-field">
					<label for="open-pin2">비밀번호 확인 <span class="req" aria-hidden="true">*</span><span class="sr-only">(필수)</span></label>
					<input id="open-pin2" type="password" name="pin2" required inputmode="numeric" pattern="\d{4}" maxlength="4" autocomplete="new-password">
				</div>
			</div>
			<p id="open-pin-help" class="form-help">숫자 4자리 · 출금·이체·해지할 때 확인해요 (5번 틀리면 계좌가 잠겨요)</p>

			<div class="form-field">
				<label for="open-initial">처음 넣을 돈 (선택)</label>
				<input id="open-initial" type="text" name="initial" value="<%= h(initial) %>" inputmode="numeric" placeholder="예) 10,000" aria-describedby="open-initial-help">
				<p id="open-initial-help" class="form-help">비워 두면 0원으로 만들어요.</p>
			</div>

			<button type="submit" class="btn btn-primary btn-block">계좌 만들기</button>
		</form>
	</div>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
