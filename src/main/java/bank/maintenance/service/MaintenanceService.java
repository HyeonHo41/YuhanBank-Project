package bank.maintenance.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

import bank.common.exception.BankException;
import bank.maintenance.dao.MaintenanceDAO;
import bank.common.util.DBUtil;
import bank.account.dao.Sql;
import bank.account.dao.Db;

// 은행 점검 일정 및 상태 관리.
public class MaintenanceService {

    private final MaintenanceDAO maintenanceDAO =
            new MaintenanceDAO();

    public static boolean isMaintenance(Connection conn) throws SQLException {
        String sql = "SELECT COUNT(*) FROM BANK_MAINTENANCE "
                + "WHERE STATUS IN ('SCHEDULED','RUNNING') "
                + "AND START_TIME <= LOCALTIMESTAMP AND END_TIME > LOCALTIMESTAMP";
        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1) > 0;
        }
    }

    public static void requireOpen(Connection conn) throws SQLException {
        if (isMaintenance(conn)) throw new BankException("은행 점검 시간입니다. 거래가 제한됩니다.");
    }

    // 관리자 권한으로 점검 일정 등록.
    public long register(String adminMemberId, LocalDateTime start, LocalDateTime end, String description) {
        Db.read(conn -> {
            maintenanceDAO.requireAdmin(conn, adminMemberId);
            return null;
        });
        if (start == null || end == null || !end.isAfter(start)) {
            throw new BankException("점검 종료 시각은 시작 시각보다 뒤여야 합니다.");
        }
        return Db.tx(conn -> maintenanceDAO.create(conn,start,end,description));
    }

    // 점검 시간에 맞춰 상태 변경.
    public void updateStatuses() {
        Db.tx(conn -> {
            // 종료된 점검 완료 처리.
            Sql.update(conn, "UPDATE BANK_MAINTENANCE SET STATUS='COMPLETED' "
                    + "WHERE STATUS IN ('SCHEDULED','RUNNING') AND END_TIME <= LOCALTIMESTAMP");
            // 시작된 점검 실행 처리.
            Sql.update(conn, "UPDATE BANK_MAINTENANCE SET STATUS='RUNNING' "
                    + "WHERE STATUS='SCHEDULED' AND START_TIME <= LOCALTIMESTAMP "
                    + "AND END_TIME > LOCALTIMESTAMP");
            return null;
        });
    }

    public boolean isMaintenanceNow() {
        try (Connection conn = DBUtil.getConnection()) {
            return isMaintenance(conn);
        } catch (SQLException e) {
            throw new BankException("은행 점검 상태 확인 중 오류가 발생했습니다.", e);
        }
    }
    // 점검 일정 조회.
    public java.util.List<bank.maintenance.dto.MaintenanceDTO> schedules() {
        try (Connection conn = DBUtil.getConnection()) {
            return maintenanceDAO.list(conn);
        } catch (SQLException e) {
            throw new BankException("은행 점검 일정 조회 중 오류가 발생했습니다.", e);
        }
    }
}
