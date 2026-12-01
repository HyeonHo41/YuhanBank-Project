package bank.main.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import bank.account.dao.TransactionDAO;
import bank.account.dto.AccountDTO;
import bank.account.dto.TransactionDTO;
import bank.card.dto.CardDTO;
import bank.card.service.CardService;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.savings.dto.SavingsDTO;
import bank.savings.dto.TermDepositDTO;
import bank.savings.service.SavingsService;

// 현호작성
// 로그인 후 첫 화면에 보여 줄 요약 (계좌·최근 거래·가입 상품 수)
public class MainService {

	private final TransactionDAO transactionDAO = new TransactionDAO();
	private final SavingsService savingsService = new SavingsService();
	private final CardService cardService = new CardService();

	// 해지 안 된 원화 계좌 잔액 합계 (외화·청약 통장 제외)
	public BigDecimal getWonTotal(List<AccountDTO> accounts) {
		BigDecimal total = BigDecimal.ZERO;
		for (AccountDTO a : accounts) {
			if (!a.isClosed() && a.isWonAccount()) {
				total = total.add(a.getBalance());
			}
		}
		return total;
	}

	// 내 모든 계좌의 최근 거래
	public List<TransactionDTO> getRecentTransactions(String memberId, int limit) {
		try (Connection conn = DBUtil.getConnection()) {
			return transactionDAO.findRecentByMember(conn, memberId, limit);
		} catch (SQLException e) {
			throw new BankException("최근 거래 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 진행 중인 적금 수
	public int countActiveSavings(String memberId) {
		int count = 0;
		for (SavingsDTO s : savingsService.getSavings(memberId)) {
			if (s.isActive()) count++;
		}
		return count;
	}

	// 진행 중인 예금 수
	public int countActiveDeposits(String memberId) {
		int count = 0;
		for (TermDepositDTO d : savingsService.getDeposits(memberId)) {
			if (d.isActive()) count++;
		}
		return count;
	}

	// 해지 안 된 카드 수
	public int countCards(String memberId) {
		int count = 0;
		for (CardDTO c : cardService.getCards(memberId)) {
			if (!c.isClosed()) count++;
		}
		return count;
	}
}
