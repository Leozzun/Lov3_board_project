package web.mvc.service.impl;

import org.junit.jupiter.api.Test;
import web.mvc.service.impl.MeetingWarningService.Item;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// U5-4 규칙 단위 테스트: 늦은 취소 24시간 경계, 노쇼 신고 시간, 경고 제한 계산(90일 창·3회·30일·제한 시작 = 3번째 경고 시각)
class MeetingWarningRuleTest {

    private static final LocalDateTime MEET = LocalDateTime.of(2026, 12, 25, 18, 0);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 10, 0);
    private final MeetingSettings settings = new MeetingSettings(DayOfWeek.FRIDAY, LocalTime.of(18, 0), 48, 120, 16, 24, 32, 12, 24, 0, 9, 12, 24, 24);

    @Test
    void 늦은_취소는_미팅_24시간_전이_지난_뒤부터_딱_24시간_전은_경고_없음() {
        assertThat(settings.isLateCancel(MEET, MEET.minusHours(25))).isFalse();
        assertThat(settings.isLateCancel(MEET, MEET.minusHours(24))).isFalse();
        assertThat(settings.isLateCancel(MEET, MEET.minusHours(24).plusSeconds(1))).isTrue();
        assertThat(settings.isLateCancel(MEET, MEET.minusMinutes(1))).isTrue();
    }

    @Test
    void 노쇼_신고는_미팅_시각부터_24시간_안() {
        assertThat(settings.isNoShowReportOpen(MEET, MEET.minusSeconds(1))).isFalse();
        assertThat(settings.isNoShowReportOpen(MEET, MEET)).isTrue();
        assertThat(settings.isNoShowReportOpen(MEET, MEET.plusHours(24).minusSeconds(1))).isTrue();
        assertThat(settings.isNoShowReportOpen(MEET, MEET.plusHours(24))).isFalse();
    }

    private static Item w(int count, LocalDateTime at) {
        return new Item(null, "X", count, at);
    }

    private static LocalDateTime until(List<Item> items) {
        return MeetingWarningService.restrictedUntil(items, NOW, 90, 3, 30);
    }

    @Test
    void 경고_3회가_90일_안에_쌓인_시각부터_30일() {
        assertThat(until(List.of(w(1, NOW.minusDays(20)), w(1, NOW.minusDays(10)), w(1, NOW.minusDays(3))))).isEqualTo(NOW.minusDays(3).plusDays(30));
        assertThat(until(List.of(w(1, NOW.minusDays(20)), w(1, NOW.minusDays(10))))).isNull();
        assertThat(until(List.of(w(2, NOW.minusDays(5)), w(1, NOW.minusDays(1))))).isEqualTo(NOW.minusDays(1).plusDays(30));   // 노쇼 2 + 1
    }

    @Test
    void 구십일이_지난_경고는_빠지고_삼십일이_지나면_제한도_끝() {
        assertThat(until(List.of(w(1, NOW.minusDays(120)), w(1, NOW.minusDays(10)), w(1, NOW.minusDays(3))))).isNull();          // 첫 경고는 3번째 때 90일 밖
        assertThat(until(List.of(w(1, NOW.minusDays(70)), w(1, NOW.minusDays(60)), w(1, NOW.minusDays(40))))).isNull();          // 40일 전에 시작 → 10일 전 끝
        assertThat(until(List.of(w(1, NOW.minusDays(50)), w(1, NOW.minusDays(45)), w(1, NOW.minusDays(29))))).isEqualTo(NOW.plusDays(1));
    }
}
