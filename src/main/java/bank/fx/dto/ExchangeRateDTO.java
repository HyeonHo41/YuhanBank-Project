package bank.fx.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 성현작성
public class ExchangeRateDTO {

	private long exchangeId;              // EXCHANGE_PK
	private Currency currency;            // USD / JPY / CNY / EUR
	private BigDecimal exchangeRate;      // 1통화당 원
	private LocalDateTime updatedAt;

	// 화면용 (직전 환율, 전광판 ▲▼ 표시)
	private BigDecimal prevRate;

	public ExchangeRateDTO() {
	}

	// 직전 대비 변동폭 (직전 값이 없으면 0)
	public BigDecimal getChange() {
		if (prevRate == null || exchangeRate == null) return BigDecimal.ZERO;
		return exchangeRate.subtract(prevRate);
	}

	// 올랐는지
	public boolean isUp() {
		return getChange().signum() > 0;
	}

	// 내렸는지
	public boolean isDown() {
		return getChange().signum() < 0;
	}

	public long getExchangeId() {
		return exchangeId;
	}

	public void setExchangeId(long exchangeId) {
		this.exchangeId = exchangeId;
	}

	public Currency getCurrency() {
		return currency;
	}

	public void setCurrency(Currency currency) {
		this.currency = currency;
	}

	public BigDecimal getExchangeRate() {
		return exchangeRate;
	}

	public void setExchangeRate(BigDecimal exchangeRate) {
		this.exchangeRate = exchangeRate;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public BigDecimal getPrevRate() {
		return prevRate;
	}

	public void setPrevRate(BigDecimal prevRate) {
		this.prevRate = prevRate;
	}

	@Override
	public String toString() {
		return "ExchangeRateDTO [exchangeId=" + exchangeId + ", currency=" + currency
				+ ", exchangeRate=" + exchangeRate + ", prevRate=" + prevRate
				+ ", updatedAt=" + updatedAt + "]";
	}
}