package bank.metal.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.ThreadLocalRandom;
import java.sql.SQLIntegrityConstraintViolationException;

import bank.account.dto.AccountDTO;
import bank.account.dto.TransactionDTO;
import bank.account.dto.TxType;
import bank.account.service.AccountService;
import bank.account.service.MoneyService;
import bank.common.util.MoneyUtil;
import bank.metal.dto.MetalTradeType;
import bank.metal.dto.MetalType;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.metal.dao.MetalHistoryDAO;
import bank.metal.dao.MetalHoldingDAO;
import bank.metal.dao.MetalPriceDAO;
import bank.metal.dto.MetalHistoryDTO;
import bank.metal.dto.MetalHoldingDTO;
import bank.metal.dto.MetalPriceDTO;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;

// 성현작성
public class MetalService {
	
	public static final double MAX_CHANGE_PERCENT = 0.3;                       // 한 번에 최대 ±0.3% 변동
	private static final BigDecimal LIMIT_PERCENT = new BigDecimal("10");     // 기준 시세 ±10% 밖으로는 안 나감
	private static final BigDecimal MAX_GRAM = new BigDecimal("1000");   // 한 번에 거래할 수 있는 최대 중량 (g)
	private final MetalPriceDAO priceDAO = new MetalPriceDAO();
	private final MetalHoldingDAO holdingDAO = new MetalHoldingDAO();
	private final MetalHistoryDAO historyDAO = new MetalHistoryDAO();
	private final AccountService accountService = new AccountService();
	private final MoneyService moneyService = new MoneyService();

	// 종류별 현재 시세 + 직전 시세 (전광판, 시세 데몬이 아직 안 돌았으면 빈 목록)
	public List<MetalPriceDTO> getPrices() {
		try (Connection conn = DBUtil.getConnection()) {
			return priceDAO.findLatestAll(conn);
		} catch (SQLException e) {
			throw new BankException("금·은 시세 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 내 금·은 보유량 (한 번도 안 산 종류는 목록에 없음)
	public List<MetalHoldingDTO> getHoldings(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return holdingDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("금·은 보유량 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 내 금·은 거래 내역 (최신순)
	public List<MetalHistoryDTO> getHistories(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return historyDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("금·은 거래 내역 조회 중 오류가 발생했습니다.", e);
		}
	}
	
	// 금·은 매수·매도 (비밀번호 확인 + 지금 시세로 바로 처리) -> 거래 기록 반환
	public MetalHistoryDTO trade(String memberId, long accountId, String pin,
			String metalTypeText, String tradeTypeText, String gramText) {
		MetalType metalType = parseMetalType(metalTypeText);
		MetalTradeType tradeType = parseTradeType(tradeTypeText);
		BigDecimal gram = parseGram(gramText);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				// 원화 계좌 : 비밀번호 확인 (틀리면 실패 횟수 commit 후 예외) + 원화 계좌인지
				AccountDTO won = accountService.verifyPin(conn, memberId, accountId, pin);
				if (!won.isWonAccount()) {
					throw new BankException("입출금·저축 계좌로만 금·은을 거래할 수 있습니다.");
				}

				// 지금 시세로 금액 확정
				MetalPriceDTO price = priceDAO.findLatest(conn, metalType);
				if (price == null) {
					throw new BankException("시세 정보가 아직 없습니다. 잠시 후 다시 시도해주세요.");
				}
				BigDecimal total = toKrw(gram, price.getPricePerGram(), tradeType);
				if (total.signum() <= 0) {
					throw new BankException("거래 금액이 너무 작습니다. 중량을 늘려주세요.");
				}

				// 잠금 순서 : 원화 계좌 (verifyPin) -> 보유량 행
				MetalHoldingDTO holding = holdingDAO.findForUpdate(conn, memberId, metalType);
				BigDecimal held = (holding == null) ? BigDecimal.ZERO : holding.getMetalAmount();
				String desc = metalType.getLabel() + " " + gram.toPlainString() + "g";

				if (tradeType == MetalTradeType.BUY) {
					// 매수 : 원화 출금 (잔액 부족이면 MoneyService가 예외) -> 보유량 증가
					moneyService.withdraw(conn, new TransactionDTO(accountId, TxType.METAL_BUY, total, desc + " 매수"));
					if (holding == null) {
						holdingDAO.insert(conn, memberId, metalType, gram);
					} else {
						holdingDAO.updateAmount(conn, memberId, metalType, held.add(gram));
					}
				} else {
					// 매도 : 보유량 확인 -> 보유량 감소 -> 원화 입금
					if (held.compareTo(gram) < 0) {
						throw new BankException("보유 " + metalType.getLabel() + "이(가) 부족합니다. (보유: "
								+ held.toPlainString() + "g)");
					}
					holdingDAO.updateAmount(conn, memberId, metalType, held.subtract(gram));
					moneyService.deposit(conn, new TransactionDTO(accountId, TxType.METAL_SELL, total, desc + " 매도"));
				}

				MetalHistoryDTO history = new MetalHistoryDTO();
				history.setMemberId(memberId);
				history.setAccountId(accountId);
				history.setMetalAmount(gram);
				history.setMetalPrice(price.getPricePerGram());
				history.setTotalAmount(total);
				history.setMetalType(metalType);
				history.setTradeType(tradeType);

				historyDAO.insert(conn, history);
				conn.commit();
				// 현호작성, 알림코드
				Notifier.send(memberId, NotiType.METAL, desc + " " + tradeType.getLabel() + " 완료 (" + MoneyUtil.won(total) + ")",
						"/metal?tab=history");
				return history;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLIntegrityConstraintViolationException e) {
			// 같은 종류를 처음 사는 요청이 동시에 두 번 -> 두 번째 INSERT 가 PK 중복
			throw new BankException("같은 거래가 동시에 처리되었습니다. 잠시 후 다시 시도해주세요.");
		} catch (SQLException e) {
			throw new BankException("금·은 거래 중 오류가 발생했습니다.", e);
		}
	}
	
	// 시세 변동 (데몬이 몇 초마다 호출) -> 종류별로 조금씩 올리거나 내려서 새 행 기록
	public void changePrices() {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);   // 금·은을 한 번에 (전광판에 하나만 바뀌어 보이지 않게)

			try {
				for (MetalType metalType : MetalType.values()) {
					MetalPriceDTO latest = priceDAO.findLatest(conn, metalType);

					// 처음이면 기준 시세 그대로 기록 (다음 회차부터 변동)
					BigDecimal next = (latest == null)
							? metalType.getBasePrice()
							: nextPrice(metalType, latest.getPricePerGram());

					priceDAO.insert(conn, metalType, next);
				}
				conn.commit();

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("금·은 시세 변동 처리 중 오류가 발생했습니다.", e);
		}
	}
	
	// 다음 시세 = 현재 시세 ± 무작위 (최대 0.3%), 기준 시세 ±10% 범위 안으로 맞춤
	private BigDecimal nextPrice(MetalType metalType, BigDecimal now) {
		double percent = ThreadLocalRandom.current().nextDouble(-MAX_CHANGE_PERCENT, MAX_CHANGE_PERCENT);

		BigDecimal change = now.multiply(BigDecimal.valueOf(percent))
				.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
		BigDecimal next = now.add(change);

		// 범위 : 기준 × 0.9 ~ 기준 × 1.1
		BigDecimal base = metalType.getBasePrice();
		BigDecimal gap = base.multiply(LIMIT_PERCENT).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
		BigDecimal min = base.subtract(gap);
		BigDecimal max = base.add(gap);

		if (next.compareTo(min) < 0) next = min;
		if (next.compareTo(max) > 0) next = max;

		// DB NUMBER(15,2)에 맞춰 소수 2자리
		return next.setScale(2, RoundingMode.HALF_UP);
	}
	
	// 원화 금액 = 중량 × 1g당 시세 (살 때 원 미만 올림, 팔 때 원 미만 버림)
	private BigDecimal toKrw(BigDecimal gram, BigDecimal pricePerGram, MetalTradeType tradeType) {
		RoundingMode mode = (tradeType == MetalTradeType.BUY) ? RoundingMode.UP : RoundingMode.DOWN;
		return gram.multiply(pricePerGram).setScale(0, mode);
	}

	// 화면 값 -> 금·은 종류
	private MetalType parseMetalType(String value) {
		try {
			return MetalType.valueOf(value);
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new BankException("금 / 은을 선택해주세요.");
		}
	}

	// 화면 값 -> 매수·매도
	private MetalTradeType parseTradeType(String value) {
		try {
			return MetalTradeType.valueOf(value);
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new BankException("매수 / 매도를 선택해주세요.");
		}
	}

	// 화면 값 -> 중량 (소수 4자리까지, 0보다 크고 최대 중량 이하)
	private BigDecimal parseGram(String text) {
		if (text == null || text.isBlank()) {
			throw new BankException("거래할 중량(g)을 입력해주세요.");
		}
		String clean = text.replace(",", "").trim();
		if (!clean.matches("\\d+(\\.\\d{1,4})?")) {
			throw new BankException("중량은 숫자로, 소수 넷째 자리까지 입력해주세요.");
		}
		BigDecimal value = new BigDecimal(clean);
		if (value.signum() <= 0) {
			throw new BankException("중량은 0보다 커야 합니다.");
		}
		if (value.compareTo(MAX_GRAM) > 0) {
			throw new BankException("한 번에 거래할 수 있는 중량은 " + MoneyUtil.num(MAX_GRAM) + "g 이하입니다.");
		}
		return value.setScale(4);
	}
}