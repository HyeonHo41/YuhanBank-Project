package bank.inquiry.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.inquiry.dao.InquiryDAO;
import bank.inquiry.dto.InquiryDTO;
import bank.notice.dto.NotiType;
import bank.notice.service.Notifier;

// 현호작성
public class InquiryService {

	// 글자 수 제한 상수선언 (DB 컬럼 길이와 같음)
	private static final int MAX_TITLE = 100;
	private static final int MAX_CONTENT = 2000;

	private final InquiryDAO inquiryDAO = new InquiryDAO();

	// 문의 작성 -> 관리자 전체에게 알림
	public void write(String memberId, String title, String content) {
		if (title == null || title.isBlank() || title.length() > MAX_TITLE) {
			throw new BankException("제목을 1~" + MAX_TITLE + "자로 입력해주세요.");
		}
		if (content == null || content.isBlank() || content.length() > MAX_CONTENT) {
			throw new BankException("내용을 1~" + MAX_CONTENT + "자로 입력해주세요.");
		}

		try (Connection conn = DBUtil.getConnection()) {
			InquiryDTO dto = new InquiryDTO();
			dto.setMemberId(memberId);
			dto.setTitle(title.trim());
			dto.setContent(content.trim());
			inquiryDAO.insert(conn, dto);
		} catch (SQLException e) {
			throw new BankException("문의 등록 중 오류가 발생했습니다.", e);
		}
		Notifier.sendAdmins("[새 문의] " + memberId + " : " + title.trim(), "/admin/inquiries");
	}

	// 내 문의 목록
	public List<InquiryDTO> getMyList(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return inquiryDAO.findByMember(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("문의 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 전체 문의 목록 (관리자)
	public List<InquiryDTO> getAll(boolean waitingOnly) {
		try (Connection conn = DBUtil.getConnection()) {
			return inquiryDAO.findAll(conn, waitingOnly);
		} catch (SQLException e) {
			throw new BankException("문의 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 답변 대기 문의 수 (관리자)
	public int countWaiting() {
		try (Connection conn = DBUtil.getConnection()) {
			return inquiryDAO.countWaiting(conn);
		} catch (SQLException e) {
			throw new BankException("문의 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 답변 등록 (관리자) -> 문의한 회원에게 알림
	public void answer(String adminId, long inquiryId, String answer) {
		if (answer == null || answer.isBlank() || answer.length() > MAX_CONTENT) {
			throw new BankException("답변을 1~" + MAX_CONTENT + "자로 입력해주세요.");
		}

		InquiryDTO inquiry;
		try (Connection conn = DBUtil.getConnection()) {
			inquiry = inquiryDAO.findById(conn, inquiryId);
			if (inquiry == null) {
				throw new BankException("문의를 찾을 수 없습니다.");
			}
			if (inquiryDAO.answer(conn, inquiryId, answer.trim(), adminId) == 0) {
				throw new BankException("이미 답변한 문의입니다.");
			}
		} catch (SQLException e) {
			throw new BankException("답변 등록 중 오류가 발생했습니다.", e);
		}
		Notifier.send(inquiry.getMemberId(), NotiType.INFO, "문의하신 '" + inquiry.getTitle() + "'에 답변이 등록되었습니다.", "/inquiry");
	}
}
