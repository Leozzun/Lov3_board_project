package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.dto.timetable.BusySlot;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// U4-2: 빈 시간(공강) 30분 칸 계산, 평일 09~22·주말 10~22
class FreeTimeCalculatorTest {

    private static final FreeTimeCalculator.Rules RULES = new FreeTimeCalculator.Rules(
            LocalTime.of(9, 0), LocalTime.of(22, 0), LocalTime.of(10, 0), LocalTime.of(22, 0), 30);

    private static BusySlot busy(int day, String start, String end) {
        return new BusySlot(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    private static String of(Map<Integer, List<FreeTimeCalculator.Interval>> r, int day) {
        return String.join(", ", r.get(day).stream().map(i -> i.start() + "~" + i.end()).toList());
    }

    @Test
    void 수업이_없으면_하루_범위_전체() {
        Map<Integer, List<FreeTimeCalculator.Interval>> r = FreeTimeCalculator.compute(List.of(), RULES);
        assertThat(r).hasSize(7);
        assertThat(of(r, 1)).isEqualTo("09:00~22:00");
        assertThat(of(r, 6)).isEqualTo("10:00~22:00");
        assertThat(of(r, 7)).isEqualTo("10:00~22:00");
    }

    @Test
    void 칸에_조금이라도_걸리면_뺀다() {
        Map<Integer, List<FreeTimeCalculator.Interval>> r = FreeTimeCalculator.compute(List.of(busy(1, "10:15", "11:30")), RULES);
        assertThat(of(r, 1)).isEqualTo("09:00~10:00, 11:30~22:00");
        assertThat(of(r, 2)).isEqualTo("09:00~22:00");                   // 다른 요일은 그대로
    }

    @Test
    void 겹치거나_붙은_수업은_합치고_짧은_틈은_빠진다() {
        Map<Integer, List<FreeTimeCalculator.Interval>> r = FreeTimeCalculator.compute(List.of(
                busy(2, "09:00", "10:30"), busy(2, "10:00", "11:00"),       // 겹침
                busy(2, "11:00", "12:00"),                                   // 붙음
                busy(2, "13:00", "13:30"), busy(2, "13:50", "15:00")), RULES); // 20분 틈 → 빠짐
        assertThat(of(r, 2)).isEqualTo("12:00~13:00, 15:00~22:00");
    }

    @Test
    void 범위_밖은_무시하고_걸치면_잘라낸다() {
        Map<Integer, List<FreeTimeCalculator.Interval>> r = FreeTimeCalculator.compute(List.of(
                busy(3, "07:00", "08:30"), busy(3, "21:00", "23:00"), busy(6, "09:00", "11:00")), RULES);
        assertThat(of(r, 3)).isEqualTo("09:00~21:00");
        assertThat(of(r, 6)).isEqualTo("11:00~22:00");                   // 토요일 수업이 있으면 토요일만 바뀜
        assertThat(of(r, 7)).isEqualTo("10:00~22:00");
    }

    @Test
    void 규칙을_바꾸면_결과가_바뀐다() {
        FreeTimeCalculator.Rules hour = new FreeTimeCalculator.Rules(LocalTime.of(8, 0), LocalTime.of(20, 0), LocalTime.of(12, 0), LocalTime.of(18, 0), 60);
        Map<Integer, List<FreeTimeCalculator.Interval>> r = FreeTimeCalculator.compute(List.of(busy(1, "10:15", "11:30")), hour);
        assertThat(of(r, 1)).isEqualTo("08:00~10:00, 12:00~20:00");
        assertThat(of(r, 7)).isEqualTo("12:00~18:00");
    }
}
