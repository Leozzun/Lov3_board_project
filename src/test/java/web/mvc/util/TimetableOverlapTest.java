package web.mvc.util;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// U4-1: 같은 요일 [시작, 끝)이 겹치는 과목 찾기
class TimetableOverlapTest {

    private static TimetableOverlap.Slot slot(long id, int day, String start, String end) {
        return new TimetableOverlap.Slot(id, day, LocalTime.parse(start), LocalTime.parse(end));
    }

    @Test
    void 같은_요일에_시간이_겹치면_서로_표시() {
        Map<Long, Set<Long>> r = TimetableOverlap.find(List.of(
                slot(1, 1, "09:00", "10:15"),
                slot(2, 1, "10:00", "11:00"),     // 1과 겹침
                slot(3, 1, "11:00", "12:00"),     // 2가 11:00에 끝나서 안 겹침
                slot(4, 2, "09:00", "10:15"),     // 다른 요일
                slot(1, 3, "13:00", "14:00"),
                slot(5, 3, "13:30", "15:00")));   // 1의 수요일 시간과 겹침
        assertThat(r.get(1L)).containsExactly(2L, 5L);
        assertThat(r.get(2L)).containsExactly(1L);
        assertThat(r.get(5L)).containsExactly(1L);
        assertThat(r).doesNotContainKeys(3L, 4L);
    }

    @Test
    void 같은_과목의_시간대끼리는_겹침이_아님() {
        assertThat(TimetableOverlap.find(List.of(slot(1, 1, "09:00", "11:00"), slot(1, 1, "10:00", "12:00")))).isEmpty();
    }
}
