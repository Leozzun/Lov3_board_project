package web.mvc.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AI·Google 하루 호출 횟수 (ai_daily_usage, 키: AiFeature 이름 + GOOGLE_TEXT_SEARCH/GOOGLE_DETAILS). 동시에 호출돼도 한도를 넘지 않게 조건부 UPDATE로 1씩 더함
 * 엔티티 없이 SQL만 쓰는 이유: "한도 미만일 때만 +1"을 한 문장으로 처리해야 해서
 */
@Repository
public class AiDailyUsageRepository {

    private final JdbcTemplate jdbcTemplate;

    public AiDailyUsageRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void ensureRow(LocalDate date, String feature) {
        jdbcTemplate.update("INSERT IGNORE INTO ai_daily_usage (usage_date, feature, call_count) VALUES (?, ?, 0)", date, feature);
    }

    // 주어진 기능들의 합 (AI 전체 한도용. 같은 표의 GOOGLE_* 키는 넣지 않음)
    public int sumForDate(LocalDate date, Collection<String> features) {
        String placeholders = String.join(",", Collections.nCopies(features.size(), "?"));
        List<Object> args = new ArrayList<>();
        args.add(date);
        args.addAll(features);
        Integer sum = jdbcTemplate.queryForObject("SELECT COALESCE(SUM(call_count), 0) FROM ai_daily_usage WHERE usage_date = ? AND feature IN (" + placeholders + ")",
                Integer.class, args.toArray());
        return sum == null ? 0 : sum;
    }

    // 한도 미만이면 1 더하고 true
    public boolean incrementIfBelow(LocalDate date, String feature, int limit) {
        return jdbcTemplate.update("UPDATE ai_daily_usage SET call_count = call_count + 1 WHERE usage_date = ? AND feature = ? AND call_count < ?",
                date, feature, limit) == 1;
    }

    // 한도 없이 1 더하기 (실패·거절 건수, U8)
    public void increment(LocalDate date, String key) {
        jdbcTemplate.update("INSERT INTO ai_daily_usage (usage_date, feature, call_count) VALUES (?, ?, 1) ON DUPLICATE KEY UPDATE call_count = call_count + 1", date, key);
    }

    public record DayCount(LocalDate date, String feature, int count) {
    }

    // 관리자 지표용 [from, to) (U8)
    public List<DayCount> countsBetween(LocalDate from, LocalDate to) {
        return jdbcTemplate.query("SELECT usage_date, feature, call_count FROM ai_daily_usage WHERE usage_date >= ? AND usage_date < ?",
                (rs, i) -> new DayCount(rs.getObject("usage_date", LocalDate.class), rs.getString("feature"), rs.getInt("call_count")), from, to);
    }

    public Map<String, Integer> countsForDate(LocalDate date) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        jdbcTemplate.query("SELECT feature, call_count FROM ai_daily_usage WHERE usage_date = ? ORDER BY feature",
                rs -> { counts.put(rs.getString("feature"), rs.getInt("call_count")); }, date);
        return counts;
    }
}
