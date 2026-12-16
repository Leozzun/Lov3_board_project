package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.repository.StatCountRepository;
import web.mvc.repository.StatDailyRepository;
import web.mvc.service.StatSnapshotService;
import web.mvc.stats.StatMetric;
import web.mvc.stats.StatRow;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// 미팅은 매칭·취소로 숫자가 바뀌므로 최근 60일 주를 매일 다시 세고, 더 오래된 주는 마지막 값 그대로 (원본이 1년 뒤 지워져도 남음)
@Service
@RequiredArgsConstructor
public class StatSnapshotServiceImpl implements StatSnapshotService {

    static final int MEETING_RECOUNT_DAYS = 60;
    private static final LocalDate BEGINNING = LocalDate.of(2000, 1, 1);

    private final StatCountRepository countRepository;
    private final StatDailyRepository statDailyRepository;
    private final Clock clock;

    // 이 주부터는 다시 셈 (관리자 화면도 이 주부터는 원본에서 바로 셈)
    public static LocalDate recountFromWeek(LocalDate today) {
        return today.minusDays(MEETING_RECOUNT_DAYS).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    @Override
    @Transactional
    public int snapshot() {
        LocalDate today = LocalDate.now(clock);
        LocalDate yesterday = today.minusDays(1);
        Optional<LocalDate> last = statDailyRepository.lastSnapshotDate();
        LocalDate from = last.map(d -> d.plusDays(1)).filter(d -> d.isBefore(yesterday)).orElse(last.isPresent() ? yesterday : BEGINNING);
        LocalDate fromWeek = last.map(StatSnapshotServiceImpl::recountFromWeek).orElse(BEGINNING);

        List<StatRow> rows = new ArrayList<>();
        // 전체 칸은 0명이어도 남김 (집계한 날 표시)
        rows.add(new StatRow(yesterday, StatMetric.MEMBER_TOTAL, StatRow.ALL_SCHOOLS, 0));
        rows.addAll(countRepository.state(yesterday));
        rows.addAll(countRepository.daily(from, today));
        rows.addAll(countRepository.weekly(fromWeek));

        statDailyRepository.delete(List.of(StatMetric.MEMBER_TOTAL, StatMetric.VERIFIED_TOTAL), yesterday, today);
        statDailyRepository.delete(StatMetric.dailyCounts(), from, today);
        statDailyRepository.delete(StatMetric.weeklyCounts(), fromWeek, null);
        statDailyRepository.upsert(rows);
        return rows.size();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUpToDate() {
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        return statDailyRepository.lastSnapshotDate().filter(d -> !d.isBefore(yesterday)).isPresent();
    }
}
