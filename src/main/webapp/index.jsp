<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%--
	첫 주소 (현호작성) - /main 으로 보냄 (로그인 안 했으면 LoginFilter 가 로그인 화면으로 보냄)
--%>
<% response.sendRedirect(request.getContextPath() + "/main"); %>
