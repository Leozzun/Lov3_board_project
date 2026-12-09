package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.dto.timetable.CourseDraftDto;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 Haiku 4.5 원문으로 지금 결과를 고정 (2026-12-10, 신구대 두 번째 캡처, 교수 이름은 가짜로 바꿈)
 * resources/timetable/shingu-grid-2-raw.json — 사진은 넣지 않고 모델 출력만
 * 원문 상태: 2~4교시 줄은 빈 칸을 3개 적고(실제 월·화 2개) col도 목·금으로 틀림 → 위치·col 둘 다 틀려 서버가 바로잡을 수 없음(모델 한계)
 *           6~8교시 줄은 칸이 5개(header 6개) → checkDays, 9교시 줄은 위치가 목이지만 col이 수 → col을 믿어 수로 맞게
 * 이 테스트가 깨지면 서버 동작이 바뀐 것: 의도한 변경인지 확인할 것
 */
class TimetableRealOutputTest {

    private static String raw() throws Exception {
        try (InputStream in = TimetableRealOutputTest.class.getResourceAsStream("/timetable/shingu-grid-2-raw.json")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void 신구대_두_번째_캡처_원문_결과() throws Exception {
        TimetableDraftParser.Result r = TimetableDraftParser.parse(raw(), 15);
        assertThat(r.checkDays()).isTrue();                                     // 6~8교시 칸 5개 + 9교시 col 보정
        Map<String, CourseDraftDto> byName = r.courses().stream().collect(Collectors.toMap(CourseDraftDto::getName, c -> c));
        assertThat(byName).hasSize(5);
        assertTime(byName.get("IT영어이해"), 4, "09:55", "12:35");               // 실제는 수 — 원문대로 목(모델 한계)
        assertTime(byName.get("애플리케이션프레임워크"), 5, "09:55", "12:35");     // 실제는 목 — 원문대로 금(모델 한계)
        assertTime(byName.get("IT웹올"), 1, "13:35", "16:15");                   // 이름은 모델 오독(실제 IT응용), 요일·시간은 맞음
        assertTime(byName.get("프로젝트입개선"), 2, "13:35", "16:15");
        // 6~8교시(위치 수) + 9교시(위치 목, col 수 → 수)가 한 덩어리로
        assertTime(byName.get("프로젝트메커지(렌스소프트디자인)"), 3, "13:35", "17:10");
        assertThat(byName.get("IT영어이해").getProfessor()).isEqualTo("가교수");
    }

    private static void assertTime(CourseDraftDto c, int day, String start, String end) {
        assertThat(c).isNotNull();
        assertThat(c.getTimes()).as(c.getName()).singleElement().satisfies(t -> {
            assertThat(t.getDayOfWeek()).as(c.getName()).isEqualTo(day);
            assertThat(t.getStartTime()).isEqualTo(LocalTime.parse(start));
            assertThat(t.getEndTime()).isEqualTo(LocalTime.parse(end));
        });
    }
}
