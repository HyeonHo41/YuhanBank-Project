package bank.account.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// PreparedStatement 공통 처리.
public final class Sql {

    private Sql() {
    }

    // SQL 파라미터 설정.
    public static PreparedStatement bind(Connection conn, String sql, Object... values)
            throws SQLException {
        PreparedStatement ps = conn.prepareStatement(sql);
        try {
            for (int i = 0; i < values.length; i++) {
                setValue(ps, i + 1, values[i]);
            }
            return ps;
        } catch (SQLException | RuntimeException e) {
            ps.close();
            throw e;
        }
    }

    // 등록·수정·삭제 실행.
    public static int update(Connection conn, String sql, Object... values)
            throws SQLException {
        try (PreparedStatement ps = bind(conn, sql, values)) {
            return ps.executeUpdate();
        }
    }

    // 단일 값 조회.
    public static long scalarLong(Connection conn, String sql, Object... values)
            throws SQLException {
        try (PreparedStatement ps = bind(conn, sql, values);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new SQLException("조회 결과가 없습니다.");
            }
            return rs.getLong(1);
        }
    }

    // 등록 후 생성된 기본키 조회.
    public static long insertId(Connection conn, String sql, String keyColumn,
            Object... values) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql, new String[] {keyColumn})) {
            for (int i = 0; i < values.length; i++) {
                setValue(ps, i + 1, values[i]);
            }
            if (ps.executeUpdate() != 1) {
                throw new SQLException("데이터 생성에 실패했습니다.");
            }
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new SQLException("자동 생성된 기본키를 조회할 수 없습니다.");
                }
                return rs.getLong(1);
            }
        }
    }

    // 자동 처리 대상 ID 조회.
    public static List<Long> ids(Connection conn, String sql, Object... values)
            throws SQLException {
        List<Long> result = new ArrayList<>();
        try (PreparedStatement ps = bind(conn, sql, values);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(rs.getLong(1));
            }
        }
        return result;
    }

    private static void setValue(PreparedStatement ps, int index, Object value)
            throws SQLException {
        if (value instanceof LocalDate date) {
            ps.setDate(index, Date.valueOf(date));
        } else if (value instanceof LocalDateTime datetime) {
            ps.setTimestamp(index, Timestamp.valueOf(datetime));
        } else if (value instanceof BigDecimal amount) {
            ps.setBigDecimal(index, amount);
        } else {
            ps.setObject(index, value);
        }
    }
}
