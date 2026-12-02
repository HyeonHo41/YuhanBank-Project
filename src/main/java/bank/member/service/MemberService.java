package bank.member.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import bank.common.exception.BankException;
import bank.common.exception.DuplicateMemberException;
import bank.common.util.DBUtil;
import bank.common.util.PasswordUtil;
import bank.member.dao.MemberDAO;
import bank.member.dto.LoginUser;
import bank.member.dto.MemberDTO;
import bank.member.dto.MemberRole;
import bank.member.dto.MemberStatus;
import bank.member.job.LoginLockScheduler;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;
import bank.security.dto.OtpPurpose;
import bank.security.service.OtpManager;



//현호작성
public class MemberService {

	private final MemberDAO memberDAO = new MemberDAO();
	// 잠금 횟수 상수선언
	public static final int MAX_LOGIN_FAIL = 5;
	// 잠금 시간 상수 선언 (Test용 60초)
	public static final int LOCK_SECONDS = 60;
	// 실패 문구
	private static final String LOGIN_FAIL_MSG = "아이디 또는 비밀번호가 일치하지 않습니다.";
	
	
	
	
	
	// 로그인 기능 (5회 실패 시 잠금)
	public LoginUser login(String memberId, String memberPw) {

		if (memberId == null || memberId.isBlank() ||
				memberPw == null || memberPw.isBlank()) {
			throw new BankException("아이디와 비밀번호를 입력해주세요.");
		}
		
		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);   // 트랜잭션
			
			try {
				
				MemberDTO member = memberDAO.findByIdForUpdate(conn, memberId.trim());

			
				if (member == null || member.getMemberStatus() == MemberStatus.WITHDRAWN) {
					throw new BankException(LOGIN_FAIL_MSG);
				}
				
				
				if (member.getMemberStatus() == MemberStatus.SUSPENDED) {
					throw new BankException("정지된 계정입니다. 고객센터에 문의해주세요.");
				}
				
				
				if (member.getMemberStatus() == MemberStatus.LOCKED) {
					unlockOrThrow(conn, member);
				}
				
				
				if (!PasswordUtil.matches(memberPw, member.getMemberPw())) {
					String message = loginFail(conn, member);
					conn.commit();                      // 실패 기록은 저장하고
					throw new BankException(message);   // 그다음 화면에 안내
				}
				
			
				if (member.getLoginFailCnt() > 0) {
					memberDAO.resetLoginFail(conn, member.getMemberId());
				}
				conn.commit();

				// MemberDTO 그대로 내보내기 X -> 민감한 정보를 뺀 LoginUser만 내보내기
				return new LoginUser(member.getMemberId(), member.getMemberName(),
						member.getMemberRole());
				
			} catch (SQLException | RuntimeException e) {
				// 트랜잭션 실패시 롤백
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("로그인 처리 중 오류가 발생했습니다.", e);
		}
	}
	
	// 회원가입 기능
	public void join(MemberDTO dto, String memberPw2) {
		validateJoin(dto, memberPw2);
		
		try (Connection conn = DBUtil.getConnection()){
			
			if (memberDAO.findById(conn, dto.getMemberId()) != null) {
				throw new DuplicateMemberException("이미 사용 중인 아이디입니다.");
			}
			if (dto.getEmail() != null && memberDAO.existsEmail(conn, dto.getEmail())) {
				throw new DuplicateMemberException("이미 사용 중인 이메일입니다.");
			}
		
			dto.setMemberPw(PasswordUtil.sha256(dto.getMemberPw()));
			
			memberDAO.insert(conn, dto);

		} catch (SQLIntegrityConstraintViolationException e) {
			throw new DuplicateMemberException("이미 사용중인 아이디 또는 이메일입니다.");
		} catch (SQLException e) {
			throw new BankException("회원가입 처리 중 오류가 발생하였습니다.", e);
		}
	}
	
	// 내 정보 조회 
	public MemberDTO getMyInfo(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			MemberDTO member = memberDAO.findById(conn, memberId);
			
			if (member == null || member.getMemberStatus() == MemberStatus.WITHDRAWN) {
				throw new BankException("회원 정보를 찾을 수 없습니다.");
			}
			member.setMemberPw(null);   // 화면으로 비밀번호 해시가 나가지 않게
			return member;
			
		} catch (SQLException e) {
			throw new BankException("회원 정보 조회 중 오류가 발생했습니다.", e);
		}
	}
	
	// 내 정보 수정 -> 바뀐 이름을 담은 새 LoginUser 반환 세션 갱신용
	public LoginUser updateInfo(LoginUser loginUser, MemberDTO dto) {
		// 수정 대상은 화면에서 넘어온 값이 아니라 로그인한 본인
		dto.setMemberId(loginUser.getMemberId());
		validateProfile(dto);
		
		try (Connection conn = DBUtil.getConnection()) {
			if (dto.getEmail() != null
					&& memberDAO.existsEmailExceptMe(conn, dto.getEmail(), dto.getMemberId())) {
				throw new DuplicateMemberException("이미 다른 회원이 사용 중인 이메일입니다.");
			}
			if (memberDAO.updateInfo(conn, dto) == 0) {
				throw new BankException("회원 정보를 찾을 수 없습니다.");
			}
			
			return new LoginUser(loginUser.getMemberId(), dto.getMemberName(), loginUser.getRole());
			
		} catch (SQLIntegrityConstraintViolationException e) {
			throw new DuplicateMemberException("이미 다른 회원이 사용 중인 이메일입니다.");
		} catch (SQLException e) {
			throw new BankException("회원 정보 수정 중 오류가 발생했습니다.", e);
		}
	}
	
	// 비밀번호 변경 (현재 비밀번호 확인 -> 새 비밀번호 규칙 검사 -> 해시 후 저장)
	public void changePassword(LoginUser loginUser, String currentPw, String newPw, String newPw2) {
		if (currentPw == null || currentPw.isBlank()) {
			throw new BankException("현재 비밀번호를 입력해주세요.");
		}
		validatePassword(newPw, newPw2);   // 회원가입과 같은 규칙
		if (newPw.equals(currentPw)) {
			throw new BankException("현재 비밀번호와 다른 비밀번호를 입력해주세요.");
		}
		
		try (Connection conn = DBUtil.getConnection()) {
			MemberDTO member = memberDAO.findById(conn, loginUser.getMemberId());
			
			if (member == null || member.getMemberStatus() == MemberStatus.WITHDRAWN) {
				throw new BankException("회원 정보를 찾을 수 없습니다.");
			}
			if (!PasswordUtil.matches(currentPw, member.getMemberPw())) {
				throw new BankException("현재 비밀번호가 일치하지 않습니다.");
			}
			
			memberDAO.updatePassword(conn, member.getMemberId(), PasswordUtil.sha256(newPw));
			
			
		} catch (SQLException e) {
			throw new BankException("비밀번호 변경 중 오류가 발생했습니다.", e);
		}
	}
	
	// 잠긴 계정 -> 잠금 시간이 지났으면 해제
	private void unlockOrThrow(Connection conn, MemberDTO member) throws SQLException {
		LocalDateTime until = member.getLockedUntil();
		LocalDateTime now = LocalDateTime.now();
		
		if (until == null) {
			throw new BankException("잠긴 계정입니다. 고객센터에 문의해주세요.");
		}
		// 아직 잠금 시간 -> 남은 초 안내 (0초로 보이지 않게 +1)
		if (now.isBefore(until)) {
			long leftSeconds = Duration.between(now, until).getSeconds() + 1;
			throw new BankException("비밀번호를 " + MAX_LOGIN_FAIL + "회 틀려 계정이 잠겼습니다. "
					+ leftSeconds + "초 후 다시 시도해주세요.");
		}
		
		// 잠금 시간 지남 -> DB 해제 + 실패횟수 초기화
		memberDAO.unlock(conn, member.getMemberId());
		member.setMemberStatus(MemberStatus.ACTIVE);
		member.setLoginFailCnt(0);
	}
	
	// 비밀번호 틀림 -> 실패 횟수 +1 -> 5회째면 잠금. 
	private String loginFail(Connection conn, MemberDTO member) throws SQLException {
		String memberId = member.getMemberId();
		int failCnt = member.getLoginFailCnt() + 1;   // FOR UPDATE로 잠그고 읽은 값이라 정확함
		
		memberDAO.increaseLoginFail(conn, memberId);
		
		if (failCnt >= MAX_LOGIN_FAIL) {
			LocalDateTime until = LocalDateTime.now().plusSeconds(LOCK_SECONDS);
			memberDAO.lock(conn, memberId, until);
			LoginLockScheduler.scheduleUnlock(memberId, until);
			// 현호작성, 알림코드
			Notifier.send(memberId, NotiType.SECURITY, "로그인 비밀번호를 " + MAX_LOGIN_FAIL + "회 틀려 계정이 "
					+ LOCK_SECONDS + "초 동안 잠겼습니다. 본인이 아니라면 비밀번호를 바꿔주세요.", null);
			return "비밀번호를 " + MAX_LOGIN_FAIL + "회 틀려 계정이 잠겼습니다. "
					+ LOCK_SECONDS + "초 후 다시 시도해주세요.";
		}
		return LOGIN_FAIL_MSG + " (실패 " + failCnt + "/" + MAX_LOGIN_FAIL + ")";
	}


	
	// 회원 탈퇴 (비밀번호 확인 -> 남은 상품 확인 -> 카드·계좌 해지 -> WITHDRAWN)
	public void withdraw(LoginUser loginUser, String memberPw, String otp) {
		if (memberPw == null || memberPw.isBlank()) {
			throw new BankException("비밀번호를 입력해주세요.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			conn.setAutoCommit(false);   // 카드 해지 + 계좌 해지 + 탈퇴를 한 번에

			try {
				MemberDTO member = memberDAO.findByIdForUpdate(conn, loginUser.getMemberId());

				if (member == null || member.getMemberStatus() == MemberStatus.WITHDRAWN) {
					throw new BankException("회원 정보를 찾을 수 없습니다.");
				}
				if (member.getMemberRole() == MemberRole.ADMIN) {
					throw new BankException("관리자 계정은 탈퇴할 수 없습니다.");
				}
				if (!PasswordUtil.matches(memberPw, member.getMemberPw())) {
					throw new BankException("비밀번호가 일치하지 않습니다.");
				}

				checkWithdrawBlockers(memberDAO.countWithdrawBlockers(conn, member.getMemberId()));
				OtpManager.verify(member.getMemberId(), OtpPurpose.WITHDRAW, otp);

				memberDAO.closeAllCards(conn, member.getMemberId());
				memberDAO.closeAllAccounts(conn, member.getMemberId());
				memberDAO.withdraw(conn, member.getMemberId());
				conn.commit();

			} catch (SQLException | RuntimeException e) {
				DBUtil.rollback(conn);
				throw e;
			}

		} catch (SQLException e) {
			throw new BankException("회원 탈퇴 중 오류가 발생했습니다.", e);
		}
	}

	// 남은 상품이 하나라도 있으면 무엇을 정리해야 하는지 안내
	private void checkWithdrawBlockers(Map<String, Integer> counts) {
		if (counts.get("BALANCE_ACCOUNTS") > 0) {
			throw new BankException("잔액이 남아 있는 계좌가 있습니다. 모두 출금·이체한 뒤 탈퇴해주세요.");
		}
		if (counts.get("FOREIGN_BALANCE") > 0) {
			throw new BankException("외화 잔액이 남아 있습니다. 원화로 환전한 뒤 탈퇴해주세요.");
		}
		if (counts.get("SAVINGS") > 0) {
			throw new BankException("진행 중인 적금이 있습니다. 해지하거나 만기 후 탈퇴해주세요.");
		}
		if (counts.get("DEPOSITS") > 0) {
			throw new BankException("진행 중인 정기예금이 있습니다. 해지하거나 만기 후 탈퇴해주세요.");
		}
		if (counts.get("LOANS") > 0) {
			throw new BankException("상환하지 않은 대출(또는 심사 중인 대출)이 있어 탈퇴할 수 없습니다.");
		}
		if (counts.get("METALS") > 0) {
			throw new BankException("보유 중인 금·은이 있습니다. 매도한 뒤 탈퇴해주세요.");
		}
		if (counts.get("SUBSCRIPTIONS") > 0) {
			throw new BankException("가입 중인 청약이 있습니다. 해지한 뒤 탈퇴해주세요.");
		}
		if (counts.get("TRANSFERS") > 0) {
			throw new BankException("진행 중인 자동이체·예약이체가 있습니다. 해지·취소한 뒤 탈퇴해주세요.");
		}
	}

	// 회원가입 정규식 
	private void validateJoin(MemberDTO dto, String memberPw2) {
		String id = dto.getMemberId();

		if (id == null || !id.matches("[a-z0-9]{4,20}")) {
			throw new BankException("아이디는 영문 소문자와 숫자 4~20자로 입력해주세요.");
		}
		validatePassword(dto.getMemberPw(), memberPw2);   // 비밀번호 변경과 같은 규칙
		validateProfile(dto);                             // 정보 수정과 같은 규칙
	}
	
	// 비밀번호 규칙 + 확인 일치 검사 
	private void validatePassword(String pw, String pw2) {
		if (pw == null || !pw.matches("(?=.*[A-Za-z])(?=.*\\d).{8,20}")) {
			throw new BankException("비밀번호는 영문과 숫자를 포함해 8~20자로 입력해주세요.");
		}
		if (!pw.equals(pw2)) {
			throw new BankException("비밀번호 확인이 일치하지 않습니다.");
		}
	}
	
	// 이름, 전화번호, 이메일, 생년월일 검사 (회원가입·정보 수정 같이 씀)
	private void validateProfile(MemberDTO dto) {
		String name  = dto.getMemberName();
		String phone = dto.getPhone();
		String email = dto.getEmail();
		LocalDate birth = dto.getBirthDate();
		
		if (name == null || name.isBlank() || name.length() > 30) {
			throw new BankException("이름을 입력해주세요. (30자 이내)");
		}
		if (phone == null || !phone.matches("010-\\d{4}-\\d{4}")) {
			throw new BankException("전화번호는 010-1234-5678 형식으로 입력해주세요.");
		}
		if (email != null && !email.matches("[\\w.+-]+@[\\w-]+\\.[\\w.]+")) {
			throw new BankException("이메일 형식이 올바르지 않습니다.");
		}
		
		// 생년월일 필수 입력 + 미래 날짜는 안 됨
		if (birth == null) {
			throw new BankException("생년월일을 입력해주세요.");
		}
		if (birth.isAfter(LocalDate.now())) {
			throw new BankException("생년월일은 오늘 이후 날짜일 수 없습니다.");
		}
	}
}
