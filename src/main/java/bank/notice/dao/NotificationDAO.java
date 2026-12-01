package bank.notice.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import bank.notice.dto.NotiType;
import bank.notice.dto.NotificationDTO;

// 현호작성
public class NotificationDAO {

	// 알림 저장
	public int insert(Connection conn, NotificationDTO dto) throws SQLException {
		String sql = "INSERT INTO NOTIFICATION (MEMBER_ID, NOTI_TYPE, MESSAGE, LINK_URL) VALUES (?, ?, ?, ?)";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, dto.getMemberId());
			ps.setString(2, dto.getNotiType().name());
			ps.setString(3, dto.getMessage());
			ps.setString(4, dto.getLinkUrl());
			return ps.executeUpdate();
		}
	}

	// 최근 알림 (최신순, limit개)
	public List<NotificationDTO> findRecent(Connection conn, String memberId, int limit) throws SQLException {
		String sql = "SELECT * FROM NOTIFICATION WHERE MEMBER_ID = ? ORDER BY NOTI_ID DESC FETCH FIRST ? ROWS ONLY";

		List<NotificationDTO> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			ps.setInt(2, limit);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					list.add(notificationDtoMapper(rs));
				}
			}
		}
		return list;
	}

	// 안 읽은 알림 수 (헤더 종 아이콘)
	public int countUnread(Connection conn, String memberId) throws SQLException {
		String sql = "SELECT COUNT(*) FROM NOTIFICATION WHERE MEMBER_ID = ? AND IS_READ = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				rs.next();
				return rs.getInt(1);
			}
		}
	}

	// 본인 알림 1건 조회 (남의 알림이면 null)
	public NotificationDTO findOwned(Connection conn, long notiId, String memberId) throws SQLException {
		String sql = "SELECT * FROM NOTIFICATION WHERE NOTI_ID = ? AND MEMBER_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, notiId);
			ps.setString(2, memberId);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? notificationDtoMapper(rs) : null;
			}
		}
	}

	// 읽음 처리 (본인 알림만)
	public int markRead(Connection conn, long notiId, String memberId) throws SQLException {
		String sql = "UPDATE NOTIFICATION SET IS_READ = 'Y' WHERE NOTI_ID = ? AND MEMBER_ID = ? AND IS_READ = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, notiId);
			ps.setString(2, memberId);
			return ps.executeUpdate();
		}
	}

	// 전부 읽음 처리
	public int markAllRead(Connection conn, String memberId) throws SQLException {
		String sql = "UPDATE NOTIFICATION SET IS_READ = 'Y' WHERE MEMBER_ID = ? AND IS_READ = 'N'";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setString(1, memberId);
			return ps.executeUpdate();
		}
	}

	// 관리자 아이디 전체 (관리자 알림)
	public List<String> findAdminIds(Connection conn) throws SQLException {
		String sql = "SELECT MEMBER_ID FROM MEMBER WHERE MEMBER_ROLE = 'ADMIN' AND MEMBER_STATUS != 'WITHDRAWN'";

		List<String> list = new ArrayList<>();

		try (PreparedStatement ps = conn.prepareStatement(sql);
				ResultSet rs = ps.executeQuery()) {
			while (rs.next()) {
				list.add(rs.getString(1));
			}
		}
		return list;
	}

	// 계좌 주인 아이디 (스케줄러처럼 회원 아이디를 모를 때)
	public String findAccountOwner(Connection conn, long accountId) throws SQLException {
		String sql = "SELECT MEMBER_ID FROM ACCOUNT WHERE ACCOUNT_ID = ?";

		try (PreparedStatement ps = conn.prepareStatement(sql)) {
			ps.setLong(1, accountId);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? rs.getString(1) : null;
			}
		}
	}

	// NotificationDTO로 변환
	private NotificationDTO notificationDtoMapper(ResultSet rs) throws SQLException {

		NotificationDTO dto = new NotificationDTO();

		dto.setNotiId(rs.getLong("NOTI_ID"));
		dto.setMemberId(rs.getString("MEMBER_ID"));

		// 문자열 -> ENUM값으로 변환
		dto.setNotiType(NotiType.valueOf(rs.getString("NOTI_TYPE")));

		dto.setMessage(rs.getString("MESSAGE"));
		dto.setLinkUrl(rs.getString("LINK_URL"));

		// CHAR(1) 'Y'/'N' -> boolean
		dto.setRead("Y".equals(rs.getString("IS_READ")));

		// TimeStamp -> LocalDateTime으로 변환
		dto.setCreatedAt(rs.getObject("CREATED_AT", LocalDateTime.class));

		return dto;
	}
}
