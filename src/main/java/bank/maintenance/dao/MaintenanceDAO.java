package bank.maintenance.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.*;
import bank.common.exception.BankException;
import bank.account.dao.Sql;
import bank.maintenance.dto.MaintenanceDTO;

// 은행 점검 정보 조회 및 수정 SQL 처리.
public class MaintenanceDAO {

    public void requireAdmin(Connection conn, String memberId) throws SQLException {
        String sql = "SELECT MEMBER_ROLE, MEMBER_STATUS FROM MEMBER WHERE MEMBER_ID = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || !"ADMIN".equals(rs.getString("MEMBER_ROLE"))
                        || !"ACTIVE".equals(rs.getString("MEMBER_STATUS"))) {
                    throw new BankException("관리자만 접근할 수 있습니다.");
                }
            }
        }
    }

    public List<MaintenanceDTO> list(Connection conn) throws SQLException {
        String sql = "SELECT MAINTENANCE_ID, START_TIME, END_TIME, STATUS, DESCRIPTION "
                + "FROM BANK_MAINTENANCE ORDER BY START_TIME DESC "
                + "FETCH FIRST 100 ROWS ONLY";
        List<MaintenanceDTO> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new MaintenanceDTO(
                        rs.getLong(1), rs.getTimestamp(2).toLocalDateTime(),
                        rs.getTimestamp(3).toLocalDateTime(),
                        rs.getString(4), rs.getString(5)));
            }
        }
        return result;
    }

    public long create(Connection conn, LocalDateTime start,
            LocalDateTime end, String description) throws SQLException {
        String sql = "INSERT INTO BANK_MAINTENANCE "
                + "(START_TIME, END_TIME, DESCRIPTION) VALUES (?, ?, ?)";
        return Sql.insertId(conn, sql, "MAINTENANCE_ID",
                Timestamp.valueOf(start), Timestamp.valueOf(end), description);
    }


}
