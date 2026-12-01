package bank.admin.service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import bank.account.dto.AccountType;
import bank.account.dto.TxType;
import bank.account.service.AccountService;
import bank.admin.dao.AdminDAO;
import bank.admin.dto.AdminAccountDTO;
import bank.admin.dto.AdminMemberDTO;
import bank.admin.dto.AdminSummaryDTO;
import bank.admin.dto.StatItemDTO;
import bank.common.exception.BankException;
import bank.common.listener.SessionRegistry;
import bank.common.util.DBUtil;
import bank.inquiry.dto.InquiryDTO;
import bank.inquiry.service.InquiryService;
import bank.member.dao.MemberDAO;
import bank.member.dto.MemberDTO;
import bank.member.dto.MemberRole;
import bank.member.dto.MemberStatus;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;
import bank.security.dto.SuspiciousLogDTO;
import bank.security.service.SuspiciousWatcher;

// 현호작성
// 관리자 기능 (조회 SQL은 AdminDAO, 다른 기능의 처리는 각 Service에 맡김)
public class AdminService {

	private static final int DAILY_DAYS = 7;   // 일별 통계 기간 (최근 7일)

	private final AdminDAO adminDAO = new AdminDAO();
	private final MemberDAO memberDAO = new MemberDAO();
	private final AccountService accountService = new AccountService();
	private final InquiryService inquiryService = new InquiryService();

	// 관리자 메인 요약
	public AdminSummaryDTO getSummary() {
		try (Connection conn = DBUtil.getConnection()) {
			AdminSummaryDTO summary = adminDAO.findSummary(conn, LocalDate.now().atStartOfDay());
			summary.setSessions(SessionRegistry.size());
			return summary;
		} catch (SQLException e) {
			throw new BankException("요약 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 회원 목록 (아이디·이름 검색)
	public List<AdminMemberDTO> getMembers(String keyword) {
		try (Connection conn = DBUtil.getConnection()) {
			return adminDAO.findMembers(conn, keyword);
		} catch (SQLException e) {
			throw new BankException("회원 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 회원 정지(SUSPENDED) / 정지·잠금 해제(ACTIVE)
	public void changeMemberStatus(String adminId, String memberId, String statusText) {
		MemberStatus status;
		if ("ACTIVE".equals(statusText)) {
			status = MemberStatus.ACTIVE;
		} else if ("SUSPENDED".equals(statusText)) {
			status = MemberStatus.SUSPENDED;
		} else {
			throw new BankException("잘못된 상태 값입니다.");
		}
		if (adminId.equals(memberId)) {
			throw new BankException("자기 자신의 상태는 바꿀 수 없습니다.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);

			try {
				MemberDTO member = memberDAO.findByIdForUpdate(conn, memberId);
				if (member == null) {
					throw new BankException("회원을 찾을 수 없습니다.");
				}
				if (member.getMemberRole() == MemberRole.ADMIN) {
					throw new BankException("관리자 계정은 정지할 수 없습니다.");
				}
				if (member.getMemberStatus() == MemberStatus.WITHDRAWN) {
					throw new BankException("탈퇴한 회원입니다.");
				}
				adminDAO.updateMemberStatus(conn, memberId, status);
				conn.commit();

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("회원 상태 변경 중 오류가 발생했습니다.", e);
		}

		Notifier.send(memberId, NotiType.SECURITY, (status == MemberStatus.SUSPENDED)
				? "관리자에 의해 계정 이용이 정지되었습니다. 고객센터에 문의해주세요."
				: "계정 이용 정지(또는 잠금)가 해제되었습니다.", null);
	}

	// 전체 계좌
	public List<AdminAccountDTO> getAccounts() {
		try (Connection conn = DBUtil.getConnection()) {
			return adminDAO.findAccounts(conn);
		} catch (SQLException e) {
			throw new BankException("계좌 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 계좌 잠금 해제 (계좌 비밀번호 5회 오류)
	public void unlockAccount(long accountId) {
		accountService.unlock(accountId);
	}

	// 이상 거래 목록
	public List<SuspiciousLogDTO> getSuspicious() {
		return SuspiciousWatcher.getLogs(false);
	}

	// 이상 거래 확인 처리
	public void checkSuspicious(String adminId, long logId) {
		SuspiciousWatcher.check(logId, adminId);
	}

	// 고객 문의 목록
	public List<InquiryDTO> getInquiries() {
		return inquiryService.getAll(false);
	}

	// 고객 문의 답변
	public void answerInquiry(String adminId, long inquiryId, String answer) {
		inquiryService.answer(adminId, inquiryId, answer);
	}

	// 통계 : 회원 상태별
	public List<StatItemDTO> getMemberStats() {
		return stat(conn -> adminDAO.statMembersByStatus(conn), key -> MemberStatus.valueOf(key).getLabel());
	}

	// 통계 : 계좌 종류별
	public List<StatItemDTO> getAccountStats() {
		return stat(conn -> adminDAO.statAccountsByType(conn), key -> AccountType.valueOf(key).getLabel());
	}

	// 통계 : 오늘 거래 유형별
	public List<StatItemDTO> getTodayTxStats() {
		return stat(conn -> adminDAO.statTxByType(conn, LocalDate.now().atStartOfDay()),
				key -> TxType.valueOf(key).getLabel());
	}

	// 통계 : 최근 7일 일별 거래
	public List<StatItemDTO> getDailyTxStats() {
		return stat(conn -> adminDAO.statDailyTx(conn, LocalDate.now().minusDays(DAILY_DAYS - 1).atStartOfDay()),
				key -> key);
	}

	// 통계 : 상품별 합계
	public Map<String, BigDecimal> getProductStats() {
		try (Connection conn = DBUtil.getConnection()) {
			return adminDAO.statProducts(conn);
		} catch (SQLException e) {
			throw new BankException("통계 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 통계 조회 + 화면 이름 채우기
	private List<StatItemDTO> stat(SqlFunction query, Function<String, String> toLabel) {
		try (Connection conn = DBUtil.getConnection()) {
			List<StatItemDTO> list = query.apply(conn);
			for (StatItemDTO item : list) {
				item.setLabel(toLabel.apply(item.getKey()));
			}
			return list;
		} catch (SQLException e) {
			throw new BankException("통계 조회 중 오류가 발생했습니다.", e);
		}
	}

	// SQLException을 던질 수 있는 조회 (Function은 checked 예외를 못 던져서 따로 만듦)
	@FunctionalInterface
	private interface SqlFunction {
		List<StatItemDTO> apply(Connection conn) throws SQLException;
	}
}
