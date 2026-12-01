package bank.account.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import bank.account.dao.AccountDAO;
import bank.account.dao.TransactionDAO;
import bank.account.dto.AccountDTO;
import bank.account.dto.AccountStatus;
import bank.account.dto.TransactionDTO;
import bank.common.exception.BankException;
import bank.common.util.MoneyUtil;

// 현호작성
public class MoneyService {

	private final AccountDAO accountDAO = new AccountDAO();
	private final TransactionDAO transactionDAO = new TransactionDAO();

	// 계좌 행잠금(for update) 조회 
	public AccountDTO lock(Connection conn, long accountId) throws SQLException {
		AccountDTO account = accountDAO.findByIdForUpdate(conn, accountId);
		if (account == null) {
			throw new BankException("존재하지 않는 계좌입니다.");
		}
		return account;
	}

	// 자동 작업 중복 확인 
	public boolean isProcessed(Connection conn, long accountId, String sourceKey) throws SQLException {
		return sourceKey != null && transactionDAO.existsSourceKey(conn, accountId, sourceKey);
	}

	// 입금 -> 잔액 증가 + 거래내역 기록, 입금 후 잔액 반환
	public BigDecimal deposit(Connection conn, TransactionDTO tx) throws SQLException {
		checkAmount(tx.getAmount());

		AccountDTO account = lock(conn, tx.getAccountId());
		if (account.isClosed()) {
			throw new BankException("해지된 계좌(" + account.getAccountNumber() + ")에는 입금할 수 없습니다.");
		}

		BigDecimal newBalance = account.getBalance().add(tx.getAmount());
		accountDAO.updateBalance(conn, account.getAccountId(), newBalance);
		record(conn, tx, newBalance);
		return newBalance;
	}

	// 출금 -> 상태,잔액 확인 후 잔액 감소 + 거래내역 기록, 출금 후 잔액 반환
	public BigDecimal withdraw(Connection conn, TransactionDTO tx) throws SQLException {
		checkAmount(tx.getAmount());

		AccountDTO account = lock(conn, tx.getAccountId());
		if (!account.isActive()) {
			String reason = (account.getStatus() == AccountStatus.LOCKED) ? "잠겨" : "해지되어";
			throw new BankException("계좌(" + account.getAccountNumber() + ")가 " + reason + " 있어 출금할 수 없습니다.");
		}
		if (account.getBalance().compareTo(tx.getAmount()) < 0) {
			throw new BankException("잔액이 부족합니다. (현재 잔액: " + MoneyUtil.won(account.getBalance()) + ")");
		}

		BigDecimal newBalance = account.getBalance().subtract(tx.getAmount());
		accountDAO.updateBalance(conn, account.getAccountId(), newBalance);
		record(conn, tx, newBalance);
		return newBalance;
	}

	// 이체 -> 출금 + 입금 (거래내역 2줄을 같은 묶음 번호로), 묶음 번호 반환
	// 출금액·입금액을 따로 받는 이유 : 증여는 100% 출금, 70% 입금
	public String transfer(Connection conn, TransactionDTO out, TransactionDTO in) throws SQLException {
		long fromId = out.getAccountId();
		long toId = in.getAccountId();

		if (fromId == toId) {
			throw new BankException("같은 계좌로는 보낼 수 없습니다.");
		}

		lock(conn, Math.min(fromId, toId));
		lock(conn, Math.max(fromId, toId));

		String groupId = UUID.randomUUID().toString();
		out.setTransferGroupId(groupId);
		in.setTransferGroupId(groupId);
		out.setRelatedAccountId(toId);
		in.setRelatedAccountId(fromId);

		withdraw(conn, out);
		deposit(conn, in);
		return groupId;
	}

	// 거래내역 기록 (적요가 없으면 거래 유형 이름)
	private void record(Connection conn, TransactionDTO tx, BigDecimal balanceAfter) throws SQLException {
		tx.setBalanceAfter(balanceAfter);
		if (tx.getDescription() == null) {
			tx.setDescription(tx.getTransactionType().getLabel());
		}
		transactionDAO.insert(conn, tx);
	}

	// 금액은 0보다 커야 함
	private void checkAmount(BigDecimal amount) {
		if (amount == null || amount.signum() <= 0) {
			throw new BankException("금액은 0보다 커야 합니다.");
		}
	}
}