package web.mvc.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import web.mvc.stats.StatMetric;
import web.mvc.stats.StatRow;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 원본 표에서 지표 건수 세기 (U8). 매일 집계와 관리자 화면의 "지금" 숫자가 같은 쿼리를 씀. 건수만 읽고 회원·글 내용은 읽지 않음
@Repository
public class StatCountRepository {

    private static final String RANGE = " >= ? AND %1$s < ? ";

    private final JdbcTemplate jdbcTemplate;

    public StatCountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // 지금 회원 수·학교 인증 회원 수 (탈퇴·관리자 제외)
    public List<StatRow> state(LocalDate date) {
        Counter c = new Counter();
        jdbcTemplate.query("SELECT school_id, COUNT(*) AS c FROM member WHERE role = 'ROLE_USER' AND status <> 'WITHDRAWN' GROUP BY school_id", rs -> {
            Long school = (Long) rs.getObject("school_id");
            int n = rs.getInt("c");
            c.add(date, StatMetric.MEMBER_TOTAL, school, n);
            c.add(date, StatMetric.VERIFIED_TOTAL, school, school == null ? 0 : n);
        });
        return c.rows();
    }

    // 날짜별 건수 [from, to)
    public List<StatRow> daily(LocalDate from, LocalDate to) {
        Counter c = new Counter();
        count(c, StatMetric.SIGNUP, "m.reg_date", "m.school_id", "member m", "AND m.role = 'ROLE_USER'", from, to);
        count(c, StatMetric.WITHDRAW, "m.withdraw_date", "NULL", "member m", "AND m.role = 'ROLE_USER' AND m.status = 'WITHDRAWN'", from, to);
        // 지운 글·댓글도 완전 삭제 전이면 "쓴 수"에 포함. 전체 게시판 글은 school_id가 없어 전체에만
        count(c, StatMetric.POST, "b.reg_date", "b.school_id", "board b", "", from, to);
        count(c, StatMetric.COMMENT, "bc.reg_date", "b.school_id", "board_comment bc JOIN board b ON b.board_id = bc.board_id", "", from, to);
        count(c, StatMetric.REPORT, "r.reg_date", "CASE r.target_type WHEN 'BOARD' THEN b.school_id WHEN 'COMMENT' THEN cb.school_id ELSE tm.school_id END",
                "report r LEFT JOIN board b ON r.target_type = 'BOARD' AND b.board_id = r.target_id "
                        + "LEFT JOIN board_comment bc ON r.target_type = 'COMMENT' AND bc.board_comment_id = r.target_id LEFT JOIN board cb ON cb.board_id = bc.board_id "
                        + "LEFT JOIN member tm ON r.target_type = 'MEMBER' AND tm.member_no = r.target_id", "", from, to);
        String warning = "meeting_warning w JOIN member m ON m.member_no = w.member_no";
        count(c, StatMetric.WARNING_LINK_MISSED, "w.reg_date", "m.school_id", warning, "AND w.reason = 'LINK_MISSED'", from, to);
        count(c, StatMetric.WARNING_LATE_CANCEL, "w.reg_date", "m.school_id", warning, "AND w.reason = 'LATE_CANCEL'", from, to);
        count(c, StatMetric.WARNING_NO_SHOW, "w.reg_date", "m.school_id", warning, "AND w.reason = 'NO_SHOW'", from, to);
        count(c, StatMetric.WARNING_CANCELED, "w.canceled_date", "m.school_id", warning, "", from, to);
        count(c, StatMetric.NOSHOW_REPORT, "n.reg_date", "m.school_id", "meeting_noshow_report n JOIN member m ON m.member_no = n.target_member_no", "", from, to);
        return c.rows();
    }

    // 주별 미팅 건수. 만나는 주(week_start) 기준, fromWeek부터 (앞으로 열릴 주 포함)
    public List<StatRow> weekly(LocalDate fromWeek) {
        Counter c = new Counter();
        // 모임: 승인돼 열린 것만 (초안·취소 제외). 학팅은 참여 학교 모두에 잡히므로 전체는 따로 셈
        String opened = "m.status IN ('OPEN', 'CLOSED', 'DONE') AND m.week_start >= ?";
        jdbcTemplate.query("SELECT m.week_start AS d, m.kind, COUNT(*) AS c FROM meeting m WHERE " + opened + " GROUP BY m.week_start, m.kind",
                rs -> { c.put(rs.getObject("d", LocalDate.class), metric(rs.getString("kind"), "MEETINGS"), StatRow.ALL_SCHOOLS, rs.getInt("c")); }, fromWeek);
        jdbcTemplate.query("SELECT m.week_start AS d, m.kind, ms.school_id, COUNT(*) AS c FROM meeting m JOIN meeting_school ms ON ms.meeting_id = m.meeting_id WHERE "
                        + opened + " GROUP BY m.week_start, m.kind, ms.school_id",
                rs -> { c.put(rs.getObject("d", LocalDate.class), metric(rs.getString("kind"), "MEETINGS"), rs.getLong("school_id"), rs.getInt("c")); }, fromWeek);
        // 신청: 신청 당시 학교. 매칭된 신청 = meeting_match_id가 있는 것 (매칭 뒤 취소 포함. 매칭이 깨져 대기로 돌아간 신청은 다시 매칭돼야 셈)
        jdbcTemplate.query("SELECT m.week_start AS d, m.kind, a.school_id, COUNT(*) AS applied, "
                        + "SUM(a.meeting_match_id IS NULL AND a.status = 'CANCELED' AND a.cancel_reason = 'USER') AS user_cancel, "
                        + "SUM(a.meeting_match_id IS NOT NULL) AS matched, "
                        + "SUM(a.meeting_match_id IS NOT NULL AND a.status = 'CANCELED' AND a.cancel_reason = 'MATCH_LEFT') AS left_match, "
                        + "SUM(a.meeting_match_id IS NOT NULL AND a.status = 'CANCELED' AND a.cancel_reason IN ('LINK_MISSED', 'MATCH_CANCELED')) AS other_cancel "
                        + "FROM meeting_application a JOIN meeting m ON m.meeting_id = a.meeting_id WHERE m.week_start >= ? GROUP BY m.week_start, m.kind, a.school_id",
                rs -> {
                    LocalDate week = rs.getObject("d", LocalDate.class);
                    String kind = rs.getString("kind");
                    Long school = rs.getLong("school_id");
                    c.add(week, metric(kind, "APPLY"), school, rs.getInt("applied"));
                    c.add(week, metric(kind, "USER_CANCEL"), school, rs.getInt("user_cancel"));
                    c.add(week, metric(kind, "MATCHED"), school, rs.getInt("matched"));
                    c.add(week, metric(kind, "LEFT"), school, rs.getInt("left_match"));
                    c.add(week, metric(kind, "OTHER_CANCEL"), school, rs.getInt("other_cancel"));
                }, fromWeek);
        return c.rows();
    }

    private static StatMetric metric(String kind, String name) {
        return StatMetric.valueOf("MEET_" + kind + "_" + name);
    }

    private void count(Counter c, StatMetric metric, String dateColumn, String schoolExpr, String from, String where, LocalDate fromDate, LocalDate toDate) {
        String sql = "SELECT d, s, COUNT(*) AS c FROM (SELECT DATE(" + dateColumn + ") AS d, " + schoolExpr + " AS s FROM " + from
                + " WHERE " + dateColumn + RANGE.formatted(dateColumn) + where + ") t GROUP BY d, s";
        jdbcTemplate.query(sql, rs -> {
            long id = rs.getLong("s");
            Long school = rs.wasNull() ? null : id;   // wasNull은 바로 앞에 읽은 칸 기준이라 여기서 확인
            c.add(rs.getObject("d", LocalDate.class), metric, school, rs.getInt("c"));
        }, fromDate.atStartOfDay(), toDate.atStartOfDay());
    }

    // 학교별 건수를 모으면서 전체(0)에도 더함. 0건은 만들지 않음
    private static class Counter {
        private record Key(LocalDate date, StatMetric metric, long schoolId) {
        }

        private final Map<Key, Integer> values = new LinkedHashMap<>();

        void add(LocalDate date, StatMetric metric, Long schoolId, int n) {
            put(date, metric, StatRow.ALL_SCHOOLS, n);
            if (schoolId != null) put(date, metric, schoolId, n);
        }

        void put(LocalDate date, StatMetric metric, long schoolId, int n) {
            if (n > 0) values.merge(new Key(date, metric, schoolId), n, Integer::sum);
        }

        List<StatRow> rows() {
            List<StatRow> rows = new ArrayList<>();
            values.forEach((k, v) -> rows.add(new StatRow(k.date(), k.metric(), k.schoolId(), v)));
            return rows;
        }
    }
}
