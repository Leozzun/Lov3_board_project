package web.mvc.dto.timetable;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalTime;
import java.util.List;

// 내 빈 시간 (U4-2). 요일·시각만 있고 과목 내용은 없음. hasTimetable: 그 학기 시간표를 넣었는지
@Getter @AllArgsConstructor
public class FreeTimeResDto {

    private final int year;
    private final String term;
    private final boolean hasTimetable;
    private final Rules rules;
    private final List<Day> days;

    @Getter @AllArgsConstructor
    public static class Rules {
        private final LocalTime weekdayStart;
        private final LocalTime weekdayEnd;
        private final LocalTime weekendStart;
        private final LocalTime weekendEnd;
        private final int unitMinutes;
    }

    @Getter @AllArgsConstructor
    public static class Day {
        private final int dayOfWeek;
        private final List<Range> free;
    }

    @Getter @AllArgsConstructor
    public static class Range {
        private final LocalTime start;
        private final LocalTime end;
    }
}
