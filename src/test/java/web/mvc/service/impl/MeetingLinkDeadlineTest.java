package web.mvc.service.impl;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

// U5-3: 링크 마감 = 매칭 + 12시간, 0~9시에 걸리면 그날 12:00, 단 모임 24시간 전을 넘지 않음 (서울 시각)
class MeetingLinkDeadlineTest {

    private static final LocalDateTime FAR = LocalDateTime.of(2026, 12, 25, 18, 0);

    private static LocalDateTime deadline(LocalDateTime matchedAt, LocalDateTime meetAt) {
        return MeetingSettings.linkDeadline(matchedAt, meetAt, 12, 24, 0, 9, 12);
    }

    @Test
    void 오후_4시_매칭이면_새벽_4시가_아니라_다음_날_12시() {
        assertThat(deadline(LocalDateTime.of(2026, 12, 16, 16, 0), FAR)).isEqualTo(LocalDateTime.of(2026, 12, 17, 12, 0));
    }

    @Test
    void 오전_10시_매칭이면_그날_22시() {
        assertThat(deadline(LocalDateTime.of(2026, 12, 16, 10, 0), FAR)).isEqualTo(LocalDateTime.of(2026, 12, 16, 22, 0));
    }

    @Test
    void 경계_0시는_미루고_9시는_그대로() {
        assertThat(deadline(LocalDateTime.of(2026, 12, 16, 12, 0), FAR)).isEqualTo(LocalDateTime.of(2026, 12, 17, 12, 0));   // 0:00
        assertThat(deadline(LocalDateTime.of(2026, 12, 16, 20, 59), FAR)).isEqualTo(LocalDateTime.of(2026, 12, 17, 12, 0));  // 8:59
        assertThat(deadline(LocalDateTime.of(2026, 12, 16, 21, 0), FAR)).isEqualTo(LocalDateTime.of(2026, 12, 17, 9, 0));    // 9:00
        assertThat(deadline(LocalDateTime.of(2026, 12, 16, 11, 59), FAR)).isEqualTo(LocalDateTime.of(2026, 12, 16, 23, 59)); // 23:59
    }

    @Test
    void 모임이_가까우면_모임_24시간_전이_먼저() {
        // 16:00 매칭 → 미루면 다음 날 12:00이지만 모임이 다음 날 18:00이라 24시간 전(오늘 18:00)이 더 이름
        assertThat(deadline(LocalDateTime.of(2026, 12, 16, 16, 0), LocalDateTime.of(2026, 12, 17, 18, 0)))
                .isEqualTo(LocalDateTime.of(2026, 12, 16, 18, 0));
        // 10:00 매칭 → 22:00이지만 모임 24시간 전이 20:00
        assertThat(deadline(LocalDateTime.of(2026, 12, 16, 10, 0), LocalDateTime.of(2026, 12, 17, 20, 0)))
                .isEqualTo(LocalDateTime.of(2026, 12, 16, 20, 0));
        // 미룬 12:00이 모임 24시간 전(다음 날 6:00)보다 늦으면 6:00 (새벽이어도 모임 쪽이 우선)
        assertThat(deadline(LocalDateTime.of(2026, 12, 16, 15, 0), LocalDateTime.of(2026, 12, 18, 6, 0)))
                .isEqualTo(LocalDateTime.of(2026, 12, 17, 6, 0));
    }

    @Test
    void 밤을_넘는_범위도_설정할_수_있음() {
        // 23~9시 → 23:30이면 다음 날 12:00
        assertThat(MeetingSettings.linkDeadline(LocalDateTime.of(2026, 12, 16, 11, 30), FAR, 12, 24, 23, 9, 12))
                .isEqualTo(LocalDateTime.of(2026, 12, 17, 12, 0));
    }
}
