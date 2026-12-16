package web.mvc.stats;

import java.time.LocalDate;

// 집계 한 칸. schoolId 0 = 전체
public record StatRow(LocalDate date, StatMetric metric, long schoolId, int value) {

    public static final long ALL_SCHOOLS = 0L;
}
