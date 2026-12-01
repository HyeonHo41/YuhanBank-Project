package bank.notice.service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.logging.Logger;

import bank.common.exception.BankException;
import bank.common.util.DBUtil;
import bank.notice.dao.NotificationDAO;
import bank.notice.dto.NotiType;
import bank.notice.dto.NotificationDTO;

// 현호작성
// 알림함 -> 모든 기능이 Notifier.send(...) 한 줄로 회원에게 알림 (NOTIFICATION 테이블에 저장, 헤더 종 아이콘·알림함 화면에서 보여 줌)
// 알림은 부가 기능이라 저장에 실패해도 원래 업무는 멈추지 않음 (따로 연결해서 저장, 실패하면 로그만)
public final class Notifier {

	private static final Logger LOG = Logger.getLogger(Notifier.class.getName());
	private static final int MAX_LENGTH = 500;   // MESSAGE 컬럼 길이

	private static final NotificationDAO notificationDAO = new NotificationDAO();

	private Notifier() {
	}

	// 회원 1명에게 알림 (link : 눌렀을 때 이동할 주소, 없으면 null)
	public static void send(String memberId, NotiType type, String message, String link) {
		if (memberId == null || message == null) {
			return;
		}
		String text = (message.length() > MAX_LENGTH) ? message.substring(0, MAX_LENGTH - 3) + "..." : message;

		try (Connection conn = DBUtil.getConnection()) {
			NotificationDTO dto = new NotificationDTO();
			dto.setMemberId(memberId);
			dto.setNotiType(type);
			dto.setMessage(text);
			dto.setLinkUrl(link);
			notificationDAO.insert(conn, dto);
		} catch (SQLException | RuntimeException e) {
			LOG.warning("알림 저장 실패 (" + memberId + "): " + e.getMessage());
		}
	}

	// 계좌 주인에게 알림 (스케줄러처럼 계좌 번호만 알 때)
	public static void sendToAccountOwner(long accountId, NotiType type, String message, String link) {
		try (Connection conn = DBUtil.getConnection()) {
			send(notificationDAO.findAccountOwner(conn, accountId), type, message, link);
		} catch (SQLException | RuntimeException e) {
			LOG.warning("알림 저장 실패 (계좌 " + accountId + "): " + e.getMessage());
		}
	}

	// 관리자 전체에게 알림
	public static void sendAdmins(String message, String link) {
		try (Connection conn = DBUtil.getConnection()) {
			for (String adminId : notificationDAO.findAdminIds(conn)) {
				send(adminId, NotiType.ADMIN, message, link);
			}
		} catch (SQLException | RuntimeException e) {
			LOG.warning("관리자 알림 실패: " + e.getMessage());
		}
	}

	// 안 읽은 알림 수 (실패해도 화면이 깨지지 않게 0)
	public static int unreadCount(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			return notificationDAO.countUnread(conn, memberId);
		} catch (SQLException | RuntimeException e) {
			return 0;
		}
	}

	// 최근 알림 목록
	public static List<NotificationDTO> getRecent(String memberId, int limit) {
		try (Connection conn = DBUtil.getConnection()) {
			return notificationDAO.findRecent(conn, memberId, limit);
		} catch (SQLException e) {
			throw new BankException("알림 조회 중 오류가 발생했습니다.", e);
		}
	}

	// 알림 1건 읽음 처리 -> 이동할 주소 반환 (없거나 남의 알림이면 null)
	public static String read(String memberId, long notiId) {
		try (Connection conn = DBUtil.getConnection()) {
			NotificationDTO noti = notificationDAO.findOwned(conn, notiId, memberId);
			if (noti == null) {
				return null;
			}
			notificationDAO.markRead(conn, notiId, memberId);
			return noti.getLinkUrl();
		} catch (SQLException e) {
			throw new BankException("알림 처리 중 오류가 발생했습니다.", e);
		}
	}

	// 전부 읽음 처리
	public static void readAll(String memberId) {
		try (Connection conn = DBUtil.getConnection()) {
			notificationDAO.markAllRead(conn, memberId);
		} catch (SQLException e) {
			throw new BankException("알림 처리 중 오류가 발생했습니다.", e);
		}
	}
}
