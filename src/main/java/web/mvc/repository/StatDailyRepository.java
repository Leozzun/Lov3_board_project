package web.mvc.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import web.mvc.stats.StatMetric;
import web.mvc.stats.StatRow;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

// 날짜별 집계 표 stat_daily (V43). 복합 키 덮어쓰기라 JPA 대신 JdbcTemplate (ai_daily_usage와 같은 방식)
@Repository
public class StatDailyRepository {

    private final JdbcTemplate jdbcTemplate;

    public StatDailyRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void upsert(List<StatRow> rows) {
        jdbcTemplate.batchUpdate("INSERT INTO stat_daily (stat_date, metric, school_id, value) VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE value = VALUES(value)",
                rows, 500, (ps, r) -> {
                    ps.setObject(1, r.date());
                    ps.setString(2, r.metric().name());
                    ps.setLong(3, r.schoolId());
                    ps.setInt(4, r.value());
                });
    }

    // 다시 세기 전에 비움 (0건이 된 칸이 옛 값으로 남지 않게). from 이상 to 미만, to가 null이면 끝까지
    public void delete(Collection<StatMetric> metrics, LocalDate from, LocalDate to) {
        List<Object> args = new ArrayList<>(metrics.stream().map(Enum::name).toList());
        args.add(from);
        if (to != null) args.add(to);
        jdbcTemplate.update("DELETE FROM stat_daily WHERE metric IN (" + String.join(",", Collections.nCopies(metrics.size(), "?")) + ") AND stat_date >= ?"
                + (to == null ? "" : " AND stat_date < ?"), args.toArray());
    }

    // 한 학교(0 = 전체)의 집계, from 이상 to 미만
    public List<StatRow> find(Collection<StatMetric> metrics, long schoolId, LocalDate from, LocalDate to) {
        List<Object> args = new ArrayList<>(metrics.stream().map(Enum::name).toList());
        args.add(schoolId);
        args.add(from);
        args.add(to);
        return jdbcTemplate.query("SELECT stat_date, metric, value FROM stat_daily WHERE metric IN (" + String.join(",", Collections.nCopies(metrics.size(), "?"))
                        + ") AND school_id = ? AND stat_date >= ? AND stat_date < ?",
                (rs, i) -> new StatRow(rs.getObject("stat_date", LocalDate.class), StatMetric.valueOf(rs.getString("metric")), schoolId, rs.getInt("value")), args.toArray());
    }

    // 집계가 찍힌 마지막 날 / 첫날 (MEMBER_TOTAL 전체 칸은 찍은 날마다 꼭 있음)
    public Optional<LocalDate> lastSnapshotDate() {
        return snapshotDate("MAX");
    }

    public Optional<LocalDate> firstSnapshotDate() {
        return snapshotDate("MIN");
    }

    private Optional<LocalDate> snapshotDate(String fn) {
        Date date = jdbcTemplate.queryForObject("SELECT " + fn + "(stat_date) FROM stat_daily WHERE metric = 'MEMBER_TOTAL' AND school_id = 0", Date.class);
        return Optional.ofNullable(date).map(Date::toLocalDate);
    }
}
