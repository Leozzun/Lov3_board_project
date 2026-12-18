package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.ai.AiFeature;
import web.mvc.ai.AiOutcome;
import web.mvc.domain.School;
import web.mvc.dto.stats.AdminStatsResDto;
import web.mvc.dto.stats.AdminStatsResDto.*;
import web.mvc.domain.TimetableCourse;
import web.mvc.repository.AiDailyUsageRepository;
import web.mvc.repository.TimetableCatalogSettingRepository;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.util.SemesterCalendar;
import web.mvc.repository.SchoolRepository;
import web.mvc.repository.StatCountRepository;
import web.mvc.repository.StatDailyRepository;
import web.mvc.service.AdminStatsService;
import web.mvc.stats.StatMetric;
import web.mvc.stats.StatRow;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// 지난 날은 집계 표(stat_daily), 오늘과 아직 집계 안 된 날·최근 미팅 주는 원본에서 바로 셈 (같은 쿼리라 숫자가 이어짐)
@Service
@RequiredArgsConstructor
public class AdminStatsServiceImpl implements AdminStatsService {

    static final int WEEKS = 12;
    static final int DAYS = 30;
    static final int TOP_SCHOOLS = 10;

    private final StatCountRepository countRepository;
    private final StatDailyRepository statDailyRepository;
    private final AiDailyUsageRepository aiUsageRepository;
    private final SchoolRepository schoolRepository;
    private final TimetableSemesterRepository semesterRepository;
    private final TimetableCourseRepository courseRepository;
    private final TimetableCatalogSettingRepository catalogSettingRepository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public AdminStatsResDto getStats(Long requestedSchoolId) {
        School school = requestedSchoolId == null ? null : schoolRepository.findById(requestedSchoolId).filter(School::isActive).orElse(null);
        long schoolId = school == null ? StatRow.ALL_SCHOOLS : school.getSchoolId();
        LocalDate today = LocalDate.now(clock);
        LocalDate thisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate last = statDailyRepository.lastSnapshotDate().orElse(null);
        LocalDate recordedFrom = statDailyRepository.firstSnapshotDate().orElse(null);

        List<StatRow> state = countRepository.state(today);
        Counts daily = dailyCounts(schoolId, thisWeek.minusWeeks(WEEKS - 1), today, last);
        Counts weekly = weeklyCounts(schoolId, thisWeek.minusWeeks(WEEKS - 2), last == null ? null : StatSnapshotServiceImpl.recountFromWeek(last));

        List<Week> weeks = new ArrayList<>();
        for (int i = WEEKS - 1; i >= 0; i--) weeks.add(week(daily, thisWeek.minusWeeks(i), school != null));
        List<Day> days = new ArrayList<>();
        for (LocalDate d = today.minusDays(DAYS - 1); !d.isAfter(today); d = d.plusDays(1)) {
            days.add(new Day(d, daily.at(StatMetric.SIGNUP, d), daily.at(StatMetric.POST, d), daily.at(StatMetric.COMMENT, d), daily.at(StatMetric.REPORT, d)));
        }
        List<MeetingWeek> meetingWeeks = new ArrayList<>();
        for (int i = WEEKS - 2; i >= -1; i--) meetingWeeks.add(meetingWeek(weekly, thisWeek.minusWeeks(i)));

        Week current = weeks.get(weeks.size() - 1);
        Members members = new Members(stateOf(state, StatMetric.MEMBER_TOTAL, schoolId), stateOf(state, StatMetric.VERIFIED_TOTAL, schoolId),
                daily.sum(StatMetric.SIGNUP, today, today.plusDays(1)), current.signup(), current.withdraw());
        return new AdminStatsResDto(school == null ? null : school.getSchoolId(), school == null ? null : school.getSchoolName(),
                today, thisWeek, recordedFrom, members, weeks, days, meetingWeeks, topSchools(state), ai(today, recordedFrom),
                timetable(school == null ? null : school.getSchoolId(), today));
    }

    private Counts dailyCounts(long schoolId, LocalDate from, LocalDate today, LocalDate last) {
        LocalDate liveFrom = last == null || last.isBefore(from) ? from : last.plusDays(1);
        Counts counts = new Counts();
        if (liveFrom.isAfter(from)) counts.add(statDailyRepository.find(StatMetric.dailyCounts(), schoolId, from, liveFrom), schoolId);
        counts.add(countRepository.daily(liveFrom, today.plusDays(1)), schoolId);
        return counts;
    }

    private Counts weeklyCounts(long schoolId, LocalDate from, LocalDate recountFrom) {
        LocalDate liveFrom = recountFrom == null || recountFrom.isBefore(from) ? from : recountFrom;
        Counts counts = new Counts();
        if (liveFrom.isAfter(from)) counts.add(statDailyRepository.find(StatMetric.weeklyCounts(), schoolId, from, liveFrom), schoolId);
        counts.add(countRepository.weekly(liveFrom), schoolId);
        return counts;
    }

    private static Week week(Counts c, LocalDate start, boolean bySchool) {
        LocalDate end = start.plusWeeks(1);
        return new Week(start, c.sum(StatMetric.SIGNUP, start, end), bySchool ? null : c.sum(StatMetric.WITHDRAW, start, end),
                c.sum(StatMetric.POST, start, end), c.sum(StatMetric.COMMENT, start, end), c.sum(StatMetric.REPORT, start, end),
                c.sum(StatMetric.WARNING_LINK_MISSED, start, end), c.sum(StatMetric.WARNING_LATE_CANCEL, start, end), c.sum(StatMetric.WARNING_NO_SHOW, start, end),
                c.sum(StatMetric.WARNING_CANCELED, start, end), c.sum(StatMetric.NOSHOW_REPORT, start, end));
    }

    private static MeetingWeek meetingWeek(Counts c, LocalDate week) {
        int[] dept = {c.at(StatMetric.MEET_DEPT_MEETINGS, week), c.at(StatMetric.MEET_DEPT_APPLY, week), c.at(StatMetric.MEET_DEPT_USER_CANCEL, week),
                c.at(StatMetric.MEET_DEPT_MATCHED, week), c.at(StatMetric.MEET_DEPT_LEFT, week), c.at(StatMetric.MEET_DEPT_OTHER_CANCEL, week)};
        int[] school = {c.at(StatMetric.MEET_SCHOOL_MEETINGS, week), c.at(StatMetric.MEET_SCHOOL_APPLY, week), c.at(StatMetric.MEET_SCHOOL_USER_CANCEL, week),
                c.at(StatMetric.MEET_SCHOOL_MATCHED, week), c.at(StatMetric.MEET_SCHOOL_LEFT, week), c.at(StatMetric.MEET_SCHOOL_OTHER_CANCEL, week)};
        int[] total = new int[dept.length];
        Arrays.setAll(total, i -> dept[i] + school[i]);
        return new MeetingWeek(week, meetingCount(dept), meetingCount(school), meetingCount(total));
    }

    private static MeetingCount meetingCount(int[] n) {
        return new MeetingCount(n[0], n[1], n[2], n[3], n[4], n[5], percent(n[3], n[1] - n[2]), percent(n[4], n[3]));
    }

    private static int stateOf(List<StatRow> state, StatMetric metric, long schoolId) {
        return state.stream().filter(r -> r.metric() == metric && r.schoolId() == schoolId).mapToInt(StatRow::value).sum();
    }

    private List<SchoolCount> topSchools(List<StatRow> state) {
        List<StatRow> top = state.stream().filter(r -> r.metric() == StatMetric.MEMBER_TOTAL && r.schoolId() != StatRow.ALL_SCHOOLS)
                .sorted(Comparator.comparingInt(StatRow::value).reversed().thenComparingLong(StatRow::schoolId)).limit(TOP_SCHOOLS).toList();
        Map<Long, String> names = schoolRepository.findAllById(top.stream().map(StatRow::schoolId).toList()).stream()
                .collect(Collectors.toMap(School::getSchoolId, School::getSchoolName));
        return top.stream().map(r -> new SchoolCount(r.schoolId(), names.getOrDefault(r.schoolId(), ""), r.value())).toList();
    }

    private Ai ai(LocalDate today, LocalDate recordedFrom) {
        // 집계와 실패 건수는 같은 배포에서 시작. 첫 집계는 어제 날짜로 찍히므로 그다음 날부터 실패를 셈
        LocalDate trackedFrom = recordedFrom == null ? null : recordedFrom.plusDays(1);
        LocalDate from = today.minusDays(DAYS - 1);
        List<AiDailyUsageRepository.DayCount> usage = aiUsageRepository.countsBetween(from, today.plusDays(1));
        List<AiDay> days = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            LocalDate date = d;
            days.add(new AiDay(date, aiCount(usage, u -> u.date().equals(date), List.of(AiFeature.values()), trackedFrom)));
        }
        List<AiFeatureCount> features = Arrays.stream(AiFeature.values())
                .map(f -> new AiFeatureCount(f.name(), aiCount(usage, u -> true, List.of(f), trackedFrom)))
                .filter(f -> f.count().calls() > 0 || f.count().rejected() > 0).toList();
        return new Ai(trackedFrom, days.get(days.size() - 1).count(), aiCount(usage, u -> true, List.of(AiFeature.values()), trackedFrom), days, features);
    }

    private static AiCount aiCount(List<AiDailyUsageRepository.DayCount> usage, Predicate<AiDailyUsageRepository.DayCount> when, List<AiFeature> features, LocalDate trackedFrom) {
        int calls = sum(usage, when, features.stream().map(Enum::name).toList());
        int failed = sum(usage, when, keys(features, AiOutcome.FAILED));
        int timeout = sum(usage, when, keys(features, AiOutcome.TIMEOUT));
        int format = sum(usage, when, keys(features, AiOutcome.FORMAT));
        int trackedCalls = trackedFrom == null ? 0 : sum(usage, when.and(u -> !u.date().isBefore(trackedFrom)), features.stream().map(Enum::name).toList());
        return new AiCount(calls, failed, timeout, format, sum(usage, when, keys(features, AiOutcome.REJECTED)), percent(failed + timeout + format, trackedCalls));
    }

    private static List<String> keys(List<AiFeature> features, AiOutcome outcome) {
        return features.stream().map(outcome::key).toList();
    }

    private static int sum(List<AiDailyUsageRepository.DayCount> usage, Predicate<AiDailyUsageRepository.DayCount> when, List<String> keys) {
        return usage.stream().filter(when).filter(u -> keys.contains(u.feature())).mapToInt(AiDailyUsageRepository.DayCount::count).sum();
    }

    // 소수 한 자리 %. 분모가 0이면 null
    private static final List<String> SOURCES = List.of(TimetableCourse.SOURCE_MANUAL, TimetableCourse.SOURCE_AI_TEXT, TimetableCourse.SOURCE_AI_IMAGE, TimetableCourse.SOURCE_CATALOG);

    // 우리 과 시간표·과목 목록 (U4-6): 이번 학기. 보이는 수는 회원 화면과 같은 규칙(CatalogRule)을 아무도 빼지 않고 셈
    private Timetable timetable(Long schoolId, LocalDate today) {
        SemesterCalendar.YearTerm now = SemesterCalendar.currentOf(today);
        int bundles = semesterRepository.findVisibleBundlesForStats(schoolId, now.year(), now.term(), CatalogScope.NO_VIEWER).size();
        int courses = courseRepository.findVisibleCoursesForStats(schoolId, now.year(), now.term(), CatalogScope.NO_VIEWER).size();
        Map<String, Integer> bySource = new HashMap<>();
        for (Object[] r : courseRepository.countSourcesForStats(schoolId, now.year(), now.term())) bySource.put((String) r[0], ((Number) r[1]).intValue());
        int total = bySource.values().stream().mapToInt(Integer::intValue).sum();
        List<SourceCount> sources = SOURCES.stream().map(s -> new SourceCount(s, bySource.getOrDefault(s, 0), percent(bySource.getOrDefault(s, 0), total))).toList();
        return new Timetable(now.year(), now.term(), bundles, courses, sources, (int) catalogSettingRepository.countExcluded(schoolId));
    }

    static Double percent(int part, int whole) {
        return whole <= 0 ? null : Math.round(part * 1000.0 / whole) / 10.0;
    }

    // 고른 학교(또는 전체) 칸만 모아 날짜·지표로 찾기
    private static class Counts {
        private final Map<StatMetric, Map<LocalDate, Integer>> values = new HashMap<>();

        void add(List<StatRow> rows, long schoolId) {
            for (StatRow r : rows) {
                if (r.schoolId() == schoolId) values.computeIfAbsent(r.metric(), k -> new HashMap<>()).merge(r.date(), r.value(), Integer::sum);
            }
        }

        int at(StatMetric metric, LocalDate date) {
            return values.getOrDefault(metric, Map.of()).getOrDefault(date, 0);
        }

        // from 이상 to 미만
        int sum(StatMetric metric, LocalDate from, LocalDate to) {
            return values.getOrDefault(metric, Map.of()).entrySet().stream()
                    .filter(e -> !e.getKey().isBefore(from) && e.getKey().isBefore(to)).mapToInt(Map.Entry::getValue).sum();
        }
    }
}
