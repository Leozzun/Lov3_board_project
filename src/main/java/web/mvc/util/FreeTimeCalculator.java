package web.mvc.util;

import web.mvc.dto.timetable.BusySlot;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 빈 시간(공강) 계산 (순수 함수, U4-2, SPEC 7-3)
 * - 요일마다 하루 범위(평일·주말 따로)를 칸(기본 30분)으로 나누고, 수업에 조금이라도 걸린 칸은 뺀 뒤 이어진 빈 칸을 합침
 *   예: 10:15에 끝나는 수업 → 빈 시간은 10:30부터. 칸보다 짧은 틈은 자연히 빠짐
 * - 범위 밖 수업은 무시, 걸치면 범위만큼만 반영
 * - 미팅 경고(hasClassAt)는 칸으로 반올림하지 않으므로 이 함수를 쓰지 않음 (FreeTimeServiceImpl)
 */
public final class FreeTimeCalculator {

    private FreeTimeCalculator() {
    }

    public record Rules(LocalTime weekdayStart, LocalTime weekdayEnd, LocalTime weekendStart, LocalTime weekendEnd, int unitMinutes) {
    }

    public record Interval(LocalTime start, LocalTime end) {
    }

    // 요일(1=월 ~ 7=일) → 빈 구간 목록 (7개 요일 모두 들어 있음)
    public static Map<Integer, List<Interval>> compute(List<BusySlot> busy, Rules rules) {
        Map<Integer, List<Interval>> result = new LinkedHashMap<>();
        for (int day = 1; day <= 7; day++) {
            boolean weekend = day >= 6;
            int from = minutes(weekend ? rules.weekendStart() : rules.weekdayStart());
            int to = minutes(weekend ? rules.weekendEnd() : rules.weekdayEnd());
            final int d = day;
            List<BusySlot> dayBusy = busy.stream().filter(b -> b.dayOfWeek() == d).toList();

            List<Interval> free = new ArrayList<>();
            Integer runStart = null;
            for (int cell = from; cell < to; cell += rules.unitMinutes()) {
                int cellEnd = Math.min(cell + rules.unitMinutes(), to);
                final int cs = cell;
                boolean taken = dayBusy.stream().anyMatch(b -> minutes(b.start()) < cellEnd && cs < minutes(b.end()));
                if (!taken && runStart == null) runStart = cell;
                if (taken && runStart != null) {
                    free.add(new Interval(time(runStart), time(cell)));
                    runStart = null;
                }
            }
            if (runStart != null) free.add(new Interval(time(runStart), time(to)));
            result.put(day, free);
        }
        return result;
    }

    private static int minutes(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }

    private static LocalTime time(int minutes) {
        return minutes >= 24 * 60 ? LocalTime.MAX.withSecond(0).withNano(0) : LocalTime.of(minutes / 60, minutes % 60);
    }
}
