<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
	import="java.util.List, java.util.Map, java.math.BigDecimal, bank.admin.dto.StatItemDTO, bank.common.util.MoneyUtil" %>
<%--
	은행 통계 (현호작성) - GET /admin/stats (AdminController)
	컨트롤러가 넘기는 값 : members (회원 상태별), accounts (계좌 종류별 수 · 잔액), todayTx (오늘 거래 유형별),
	                      daily (최근 7일 일별 거래), products (상품별 합계 Map - 대출·증여·환전·금은·청약·카드·적금·예금)
	막대 길이 = 그 목록에서 가장 큰 값 대비 비율 (값은 막대 옆에 글자로도 씀)
--%>
<% request.setAttribute("pageTitle", "통계"); request.setAttribute("adminMenu", "stats"); %>
<%@ include file="/WEB-INF/views/common/header.jspf" %>
<%@ include file="/WEB-INF/views/admin/adminNav.jspf" %>
<%!
	// 막대 목록 하나 그리기 (byAmount : 금액 기준이면 true, 건수 기준이면 false)
	private String bars(List<StatItemDTO> items, boolean byAmount, String unit) {
		if (items == null || items.isEmpty()) {
			return "<p class=\"empty\">데이터가 없어요.</p>";
		}
		BigDecimal max = BigDecimal.ZERO;
		for (StatItemDTO it : items) {
			BigDecimal v = byAmount ? it.getAmount() : BigDecimal.valueOf(it.getCount());
			if (v != null && v.compareTo(max) > 0) max = v;
		}
		StringBuilder sb = new StringBuilder("<ul class=\"bar-list\">");
		for (StatItemDTO it : items) {
			BigDecimal v = byAmount ? it.getAmount() : BigDecimal.valueOf(it.getCount());
			if (v == null) v = BigDecimal.ZERO;
			// 가장 큰 값을 100% 로, 0이 아니면 최소 2% 는 보이게
			int pct = (max.signum() == 0) ? 0 : v.multiply(BigDecimal.valueOf(100)).divide(max, 0, java.math.RoundingMode.HALF_UP).intValue();
			if (v.signum() > 0 && pct < 2) pct = 2;
			String text = byAmount ? MoneyUtil.won(v) + " · " + it.getCount() + "건" : it.getCount() + unit;
			sb.append("<li><span class=\"bar-label\">").append(h(it.getLabel())).append("</span>")
			  .append("<span class=\"bar-track\" aria-hidden=\"true\"><span class=\"bar-fill\" style=\"width:").append(pct).append("%\"></span></span>")
			  .append("<span class=\"bar-value\">").append(text).append("</span></li>");
		}
		return sb.append("</ul>").toString();
	}
%>
<%
	@SuppressWarnings("unchecked") List<StatItemDTO> members = (List<StatItemDTO>) request.getAttribute("members");
	@SuppressWarnings("unchecked") List<StatItemDTO> accounts = (List<StatItemDTO>) request.getAttribute("accounts");
	@SuppressWarnings("unchecked") List<StatItemDTO> todayTx = (List<StatItemDTO>) request.getAttribute("todayTx");
	@SuppressWarnings("unchecked") List<StatItemDTO> daily = (List<StatItemDTO>) request.getAttribute("daily");
	@SuppressWarnings("unchecked") Map<String, BigDecimal> p = (Map<String, BigDecimal>) request.getAttribute("products");
%>

<div class="inner">
	<div class="page-head">
		<h1 class="page-title">은행 통계</h1>
		<p class="page-desc">회원 · 계좌 · 거래 · 상품 현황이에요. 막대 길이는 같은 표 안에서 가장 큰 값 기준이에요.</p>
	</div>

	<div class="card-grid">
		<section class="card" aria-labelledby="st-members">
			<h2 id="st-members" class="card-title">회원 상태별</h2>
			<%= bars(members, false, "명") %>
		</section>
		<section class="card" aria-labelledby="st-accounts">
			<h2 id="st-accounts" class="card-title">계좌 종류별 잔액</h2>
			<%= bars(accounts, true, "") %>
		</section>
		<section class="card" aria-labelledby="st-today">
			<h2 id="st-today" class="card-title">오늘 거래 유형별 금액</h2>
			<%= bars(todayTx, true, "") %>
		</section>
		<section class="card" aria-labelledby="st-daily">
			<h2 id="st-daily" class="card-title">최근 7일 일별 거래액</h2>
			<%= bars(daily, true, "") %>
		</section>
	</div>

	<section class="card" style="margin-top:20px" aria-labelledby="st-products">
		<h2 id="st-products" class="card-title">상품 현황</h2>
		<dl class="stat-tiles">
			<div class="stat-tile"><dt>진행 중 적금 · 예금</dt><dd><%= p.get("SAVINGS_CNT").intValue() %> · <%= p.get("DEPOSIT_CNT").intValue() %></dd></div>
			<div class="stat-tile"><dt>사용 중 카드</dt><dd><%= p.get("CARD_CNT").intValue() %>장</dd></div>
			<div class="stat-tile"><dt>대출 잔액 (<%= p.get("LOAN_CNT").intValue() %>건 · 연체 <%= p.get("LOAN_OVERDUE").intValue() %>)</dt><dd class="money"><%= MoneyUtil.won(p.get("LOAN_LEFT")) %></dd></div>
			<div class="stat-tile"><dt>증여 합계 (차감액)</dt><dd class="money"><%= MoneyUtil.won(p.get("GIFT_TOTAL")) %> <small>(<%= MoneyUtil.won(p.get("GIFT_TAX")) %>)</small></dd></div>
			<div class="stat-tile"><dt>환전 완료 원화</dt><dd class="money"><%= MoneyUtil.won(p.get("FX_TOTAL")) %></dd></div>
			<div class="stat-tile"><dt>금·은 거래액</dt><dd class="money"><%= MoneyUtil.won(p.get("METAL_TOTAL")) %></dd></div>
			<div class="stat-tile"><dt>보유 금 · 은 (g)</dt><dd><%= p.get("GOLD_G").stripTrailingZeros().toPlainString() %> · <%= p.get("SILVER_G").stripTrailingZeros().toPlainString() %></dd></div>
			<div class="stat-tile"><dt>청약 · 이상 거래 기록</dt><dd><%= p.get("SUB_CNT").intValue() %> · <%= p.get("SUSPICIOUS_CNT").intValue() %></dd></div>
		</dl>
	</section>
</div>

<%@ include file="/WEB-INF/views/common/footer.jspf" %>
