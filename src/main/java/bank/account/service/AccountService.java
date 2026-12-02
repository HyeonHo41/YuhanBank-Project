package bank.account.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import bank.account.dao.AccountDAO;
import bank.account.dao.TransactionDAO;
import bank.account.dto.AccountDTO;
import bank.account.dto.AccountStatus;
import bank.account.dto.AccountType;
import bank.account.dto.TransactionDTO;
import bank.account.dto.TxType;
import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.common.util.MoneyUtil;
import bank.common.util.PasswordUtil;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;
import bank.security.dto.OtpPurpose;
import bank.security.service.OtpManager;

// 현호작성
public class AccountService {

	public static final int MAX_PIN_FAIL = 5;   // 계좌 비밀번호 연속 실패 허용 횟수

	private static final String NOT_MINE_MSG = "본인 명의의 계좌가 아니거나 존재하지 않는 계좌입니다.";

	private final AccountDAO accountDAO = new AccountDAO();
	private final TransactionDAO transactionDAO = new TransactionDAO();
	private final MoneyService moneyService = new MoneyService();

	// 계좌 개설
	public AccountDTO open(String memberId, String type, String pin, String pin2, String initial) {
		if (!"CHECKING".equals(type) && !"SAVINGS".equals(type)) {
			throw new BankException("계좌 종류를 선택해주세요.");
		}
		PasswordUtil.checkPin(pin);
		if (!pin.equals(pin2)) {
			throw new BankException("계좌 비밀번호 확인이 일치하지 않습니다.");
		}
		// 비워 두면 0원으로 개설
		BigDecimal initAmount = (initial == null || initial.isBlank())
				? BigDecimal.ZERO : MoneyUtil.parseWon(initial);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);   // 계좌 생성 + 초기 입금을 한 번에

			try {
				AccountDTO dto = new AccountDTO();
				dto.setMemberId(memberId);
				dto.setAccountPw(PasswordUtil.sha256(pin));
				dto.setAccountType(AccountType.valueOf(type));

				long accountId = accountDAO.insert(conn, dto);

				if (initAmount.signum() > 0) {
					moneyService.deposit(conn, new TransactionDTO(accountId, TxType.DEPOSIT, initAmount, "계좌 개설 초기 입금"));
				}
				conn.commit();

				AccountDTO opened = accountDAO.findById(conn, accountId);
				Notifier.send(memberId, NotiType.MONEY, "새 계좌 " + opened.getAccountNumber() + "이(가) 개설되었습니다.", "/account/list");
				return opened;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("계좌 개설 중 오류가 발생했습니다.", e);
		}
	}

	// 내 계좌 전체 (해지 계좌 포함)
	public List<AccountDTO> getMyAccounts(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return accountDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("계좌 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 거래에 쓸 수 있는 내 원화 계좌 (화면 선택 상자용)
	public List<AccountDTO> getWonAccounts(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return accountDAO.findWonAccounts(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("계좌 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 입금 -> 입금 후 잔액 반환
	public BigDecimal deposit(String memberId, long accountId, String amountText) {
		BigDecimal amount = MoneyUtil.parseWon(amountText);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				AccountDTO account = owned(conn, memberId, accountId);
				if (!account.isWonAccount()) {
					throw new BankException("입출금·저축 계좌에만 입금할 수 있습니다.");
				}
				BigDecimal balance = moneyService.deposit(conn, new TransactionDTO(accountId, TxType.DEPOSIT, amount, "창구 입금"));
				conn.commit();
				return balance;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("입금 처리 중 오류가 발생했습니다.", e);
		}
	}

	// 출금 (계좌 비밀번호 확인) -> 출금 후 잔액 반환
	public BigDecimal withdraw(String memberId, long accountId, String pin, String amountText) {
		BigDecimal amount = MoneyUtil.parseWon(amountText);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				AccountDTO account = verifyPin(conn, memberId, accountId, pin);
				if (!account.isWonAccount()) {
					throw new BankException("입출금·저축 계좌에서만 출금할 수 있습니다.");
				}
				BigDecimal balance = moneyService.withdraw(conn, new TransactionDTO(accountId, TxType.WITHDRAW, amount, "창구 출금"));
				conn.commit();
				return balance;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("출금 처리 중 오류가 발생했습니다.", e);
		}
	}

	// 계좌이체 (비밀번호 + 1일 한도 확인) -> 이체 후 내 잔액 반환
	public BigDecimal transfer(String memberId, long fromId, String pin, String toNumber, String amountText, String otp) {
		BigDecimal amount = MoneyUtil.parseWon(amountText);

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				AccountDTO to = findByNumber(conn, toNumber);
				long toId = to.getAccountId();
				if (toId == fromId) {
					throw new BankException("같은 계좌로는 이체할 수 없습니다.");
				}

				// 교착상태 방지 -> 비밀번호 확인(보내는 계좌 잠금)보다 먼저 번호 순서대로 잠금
				moneyService.lock(conn, Math.min(fromId, toId));
				moneyService.lock(conn, Math.max(fromId, toId));

				AccountDTO from = verifyPin(conn, memberId, fromId, pin);
				if (!from.isWonAccount()) {
					throw new BankException("입출금·저축 계좌에서만 이체할 수 있습니다.");
				}
				if (!to.isActive() || !to.isWonAccount()) {
					throw new BankException("받는 계좌(" + to.getAccountNumber() + ")는 이체를 받을 수 없는 계좌입니다.");
				}
				checkDailyLimit(conn, fromId, amount);
				// 100만원 이상 -> OTP (다른 검사를 다 통과한 뒤 확인해야 번호가 헛되이 쓰이지 않음)
				OtpManager.verifyIfLarge(memberId, OtpPurpose.TRANSFER, amount, otp);

				String toName = accountDAO.findOwnerName(conn, toId);
				String fromName = accountDAO.findOwnerName(conn, fromId);
				BigDecimal balance = from.getBalance().subtract(amount);

				moneyService.transfer(conn,
						new TransactionDTO(fromId, TxType.TRANSFER_OUT, amount, "이체 → " + toName),
						new TransactionDTO(toId, TxType.TRANSFER_IN, amount, "이체 ← " + fromName));
				conn.commit();

				// 받는 사람이 다른 회원이면 입금 알림
				if (!to.getMemberId().equals(memberId)) {
					Notifier.send(to.getMemberId(), NotiType.MONEY, from.getAccountNumber() + "에서 " + MoneyUtil.won(amount)
							+ "이 입금되었습니다. (입금 계좌 " + to.getAccountNumber() + ")", "/account/history");
				}
				return balance;

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("이체 처리 중 오류가 발생했습니다.", e);
		}
	}

	// 이체 전 받는 사람 확인 (이름 가운데 가림 : 홍*동)
	public String getReceiverName(String toNumber) {
		try (Connection conn = DBUtil.getConnection()) {
			AccountDTO to = findByNumber(conn, toNumber);
			return maskName(accountDAO.findOwnerName(conn, to.getAccountId()));
		} catch (SQLException e) {
			throw new BankException("계좌 확인 중 오류가 발생했습니다.", e);
		}
	}

	// 기간별 거래내역 (기간을 비우면 최근 1개월)
	public List<TransactionDTO> getHistory(String memberId, long accountId, LocalDate from, LocalDate to) {
		LocalDate end = (to == null) ? LocalDate.now() : to;
		LocalDate start = (from == null) ? end.minusMonths(1) : from;
		if (start.isAfter(end)) {
			throw new BankException("시작일이 종료일보다 늦을 수 없습니다.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			owned(conn, memberId, accountId);
			return transactionDAO.findHistory(conn, accountId, start, end);
		} catch (SQLException e) {
			throw new BankException("거래내역 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 계좌 해지 (잔액 0원 + 연결 상품 없음 -> 연결 카드도 같이 해지)
	public void close(String memberId, long accountId, String pin) {
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				AccountDTO account = verifyPin(conn, memberId, accountId, pin);
				if (!account.isWonAccount()) {
					throw new BankException("외화 계좌는 환전 화면에서, 청약 통장은 청약 화면에서 해지해주세요.");
				}
				if (account.getBalance().signum() > 0) {
					throw new BankException("잔액이 남아 있는 계좌는 해지할 수 없습니다. (잔액: "
							+ MoneyUtil.won(account.getBalance()) + ")");
				}
				if (accountDAO.countLinkedProducts(conn, accountId) > 0) {
					throw new BankException("이 계좌에 연결된 적금·예금·자동이체·예약이체·대출·청약이 있어 해지할 수 없습니다.");
				}
				accountDAO.closeCards(conn, accountId);
				accountDAO.updateStatus(conn, accountId, AccountStatus.CLOSED);
				conn.commit();

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("계좌 해지 중 오류가 발생했습니다.", e);
		}
	}

	// 잠긴 계좌 해제 (관리자)
	public void unlock(long accountId) {
		try (Connection conn = DBUtil.getConnection()) {
			if (accountDAO.unlock(conn, accountId) == 0) {
				throw new BankException("잠긴 계좌가 아닙니다.");
			}
			Notifier.sendToAccountOwner(accountId, NotiType.SECURITY, "계좌 잠금이 관리자에 의해 해제되었습니다. 다시 거래할 수 있습니다.", "/account/list");
		} catch (SQLException e) {
			throw new BankException("계좌 잠금 해제 중 오류가 발생했습니다.", e);
		}
	}

	// 본인 계좌인지 확인 (다른 Service도 사용)
	public AccountDTO owned(Connection conn, String memberId, long accountId) throws SQLException {
		AccountDTO account = accountDAO.findById(conn, accountId);
		checkOwner(account, memberId);
		return account;
	}

	// 계좌 비밀번호 확인 (행잠금 + 5회 실패 시 계좌 잠금), 잠근 계좌 반환 (다른 Service도 사용)
	// 트랜잭션 맨 앞에서 호출 -> 틀리면 실패 횟수를 commit 하고 예외
	public AccountDTO verifyPin(Connection conn, String memberId, long accountId, String pin) throws SQLException {
		PasswordUtil.checkPin(pin);

		AccountDTO account = accountDAO.findByIdForUpdate(conn, accountId);
		checkOwner(account, memberId);

		if (account.isClosed()) {
			throw new BankException("해지된 계좌입니다.");
		}
		if (account.getStatus() == AccountStatus.LOCKED) {
			throw new BankException("계좌 비밀번호를 " + MAX_PIN_FAIL + "회 틀려 잠긴 계좌입니다. 고객센터에 잠금 해제를 요청해주세요.");
		}

		if (!PasswordUtil.matches(pin, account.getAccountPw())) {
			String message = pinFail(conn, account);
			conn.commit();                      // 실패 기록은 저장하고
			throw new BankException(message);   // 그다음 화면에 안내
		}

		if (account.getPinFailCnt() > 0) {
			accountDAO.resetPinFail(conn, accountId);
			account.setPinFailCnt(0);
		}
		return account;
	}

	// 1일 이체 한도 확인 (오늘 이체·증여 합계 + 이번 금액, 다른 Service도 사용)
	public void checkDailyLimit(Connection conn, long accountId, BigDecimal amount) throws SQLException {
		BigDecimal today = transactionDAO.sumOutToday(conn, accountId);
		if (today.add(amount).compareTo(MoneyUtil.DAILY_TRANSFER_LIMIT) > 0) {
			throw new BankException("1일 이체 한도(" + MoneyUtil.won(MoneyUtil.DAILY_TRANSFER_LIMIT) + ")를 넘습니다. "
					+ "(오늘 보낸 금액: " + MoneyUtil.won(today) + ")");
		}
	}

	// 계좌번호로 조회 (없으면 예외)
	public AccountDTO findByNumber(Connection conn, String accountNumber) throws SQLException {
		if (accountNumber == null || accountNumber.isBlank()) {
			throw new BankException("받는 계좌번호를 입력해주세요.");
		}
		AccountDTO account = accountDAO.findByNumber(conn, accountNumber.trim());
		if (account == null) {
			throw new BankException("계좌번호(" + accountNumber.trim() + ")가 존재하지 않습니다.");
		}
		return account;
	}

	// 없는 계좌 / 남의 계좌 -> 어느 쪽인지 알려 주지 않음
	private void checkOwner(AccountDTO account, String memberId) {
		if (account == null || !account.getMemberId().equals(memberId)) {
			throw new BankException(NOT_MINE_MSG);
		}
	}

	// 비밀번호 틀림 : 실패 횟수 +1 -> 5회째면 계좌 잠금. 화면에 보여 줄 메시지 반환
	private String pinFail(Connection conn, AccountDTO account) throws SQLException {
		long accountId = account.getAccountId();
		int failCnt = account.getPinFailCnt() + 1;   // FOR UPDATE로 잠그고 읽은 값이라 정확함

		accountDAO.increasePinFail(conn, accountId);

		if (failCnt >= MAX_PIN_FAIL) {
			accountDAO.updateStatus(conn, accountId, AccountStatus.LOCKED);
			// 현호작성, 알림코드
			Notifier.send(account.getMemberId(), NotiType.SECURITY, "계좌 " + account.getAccountNumber() + "의 비밀번호를 "
					+ MAX_PIN_FAIL + "회 틀려 계좌가 잠겼습니다. 본인이 아니라면 고객센터에 알려주세요.", "/inquiry");
			return "계좌 비밀번호를 " + MAX_PIN_FAIL + "회 틀려 계좌가 잠겼습니다. 고객센터에 잠금 해제를 요청해주세요.";
		}
		return "계좌 비밀번호가 일치하지 않습니다. (실패 " + failCnt + "/" + MAX_PIN_FAIL + ")";
	}

	// 이름 가운데 가리기
	private String maskName(String name) {
		if (name == null || name.length() < 2) {
			return name;
		}
		if (name.length() == 2) {
			return name.charAt(0) + "*";
		}
		return name.charAt(0) + "*".repeat(name.length() - 2) + name.charAt(name.length() - 1);
	}
}