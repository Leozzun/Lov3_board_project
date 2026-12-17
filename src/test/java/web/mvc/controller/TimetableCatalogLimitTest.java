package web.mvc.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import web.mvc.domain.Member;
import web.mvc.exception.TimetableException;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.TimetableBundleService;
import web.mvc.service.TimetableCatalogService;
import web.mvc.service.TimetableCourseCatalogService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

// 과목 목록·자동완성 호출 한도: 회원마다, 둘을 합쳐서 1분
class TimetableCatalogLimitTest {

    private static CustomMemberDetails member(long no) {
        Member m = new Member();
        m.setMemberNo(no);
        return new CustomMemberDetails(m);
    }

    @Test
    void 회원마다_목록과_자동완성을_합쳐서_세고_1분_뒤_다시_됨() {
        Clock clock = mock(Clock.class);
        Instant start = Instant.parse("2026-12-18T00:00:00Z").atZone(ZoneOffset.UTC).toInstant();
        when(clock.millis()).thenReturn(start.toEpochMilli());
        TimetableCourseCatalogService service = mock(TimetableCourseCatalogService.class);
        TimetableCatalogController controller = new TimetableCatalogController(mock(TimetableCatalogService.class), mock(TimetableBundleService.class), service, clock, 3);

        controller.getCourses(2026, "FALL", member(1));
        controller.searchCourses(2026, "FALL", "자료", member(1));
        controller.searchCourses(2026, "FALL", "자료구", member(1));
        assertThatThrownBy(() -> controller.searchCourses(2026, "FALL", "자료구조", member(1)))
                .isInstanceOfSatisfying(TimetableException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        verify(service, never()).search(1L, 2026, "FALL", "자료구조");
        assertThatCode(() -> controller.searchCourses(2026, "FALL", "자료구조", member(2))).doesNotThrowAnyException();   // 다른 회원

        when(clock.millis()).thenReturn(start.plus(Duration.ofMinutes(1)).toEpochMilli());
        assertThatCode(() -> controller.getCourses(2026, "FALL", member(1))).doesNotThrowAnyException();
    }
}
