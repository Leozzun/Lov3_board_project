package web.mvc.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * 회원별 하루 호출 횟수 (member_daily_usage). AiDailyUsageRepository와 같은 방식:
 * 동시에 호출돼도 한도를 넘지 않게 "한도 미만일 때만 +1"을 조건부 UPDATE 한 문장으로
 */
@Repository
public class MemberDailyUsageRepository {

    private final JdbcTemplate jdbcTemplate;

    public MemberDailyUsageRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void ensureRow(LocalDate date, Long memberNo, String feature) {
        jdbcTemplate.update("INSERT IGNORE INTO member_daily_usage (usage_date, member_no, feature, call_count) VALUES (?, ?, ?, 0)",
                date, memberNo, feature);
    }

    // 한도 미만이면 1 더하고 true
    public boolean incrementIfBelow(LocalDate date, Long memberNo, String feature, int limit) {
        return jdbcTemplate.update("UPDATE member_daily_usage SET call_count = call_count + 1 WHERE usage_date = ? AND member_no = ? AND feature = ? AND call_count < ?",
                date, memberNo, feature, limit) == 1;
    }

    // 미리 더한 1을 되돌림 (서버가 AI를 부르기 전에 거절한 경우, U4-4)
    public void decrement(LocalDate date, Long memberNo, String feature) {
        jdbcTemplate.update("UPDATE member_daily_usage SET call_count = call_count - 1 WHERE usage_date = ? AND member_no = ? AND feature = ? AND call_count > 0",
                date, memberNo, feature);
    }

    public int count(LocalDate date, Long memberNo, String feature) {
        List<Integer> c = jdbcTemplate.queryForList("SELECT call_count FROM member_daily_usage WHERE usage_date = ? AND member_no = ? AND feature = ?",
                Integer.class, date, memberNo, feature);
        return c.isEmpty() ? 0 : c.get(0);
    }

    // 탈퇴할 때 그 회원의 사용 횟수 전부 (U8)
    public int deleteOfMember(Long memberNo) {
        return jdbcTemplate.update("DELETE FROM member_daily_usage WHERE member_no = ?", memberNo);
    }

    // 보관 기간 (U8): before보다 이전 날짜의 사용 횟수
    public int deleteBefore(LocalDate before) {
        return jdbcTemplate.update("DELETE FROM member_daily_usage WHERE usage_date < ?", before);
    }
}
