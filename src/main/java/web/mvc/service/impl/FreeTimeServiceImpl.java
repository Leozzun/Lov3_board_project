package web.mvc.service.impl;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.dto.timetable.BusySlot;
import web.mvc.dto.timetable.FreeTimeResDto;
import web.mvc.exception.TimetableException;
import web.mvc.domain.TimetableSemester;
import web.mvc.repository.TimetableCourseTimeRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.service.FreeTimeService;
import web.mvc.util.FreeTimeCalculator;
import web.mvc.util.SemesterCalendar;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 빈 시간 (U4-2, SPEC 7-3·7-5)
 * - 시간대는 TimetableCourseTimeRepository.findBusySlots로 요일·시작·끝만 읽음 (과목 이름·강의실·교수는 안 꺼냄)
 * - 화면 공강: FreeTimeCalculator (30분 칸, 평일 09~22·주말 10~22, 설정값)
 * - 미팅 경고: 실제 시각으로 [모임 시작, 시작+길이)와 [수업 시작, 수업 끝)이 겹치는지 (10:15에 끝나는 수업이면 10:15 모임은 안 겹침)
 * - 시간 없는 과목(온라인)은 시간대가 없어서 자연히 빠짐
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FreeTimeServiceImpl implements FreeTimeService {

    private final TimetableCourseTimeRepository courseTimeRepository;
    private final TimetableSemesterRepository semesterRepository;

    @Value("${timetable.free.weekday-start:09:00}") private String weekdayStart;
    @Value("${timetable.free.weekday-end:22:00}") private String weekdayEnd;
    @Value("${timetable.free.weekend-start:10:00}") private String weekendStart;
    @Value("${timetable.free.weekend-end:22:00}") private String weekendEnd;
    @Value("${timetable.free.unit-minutes:30}") private int unitMinutes;
    @Value("${timetable.term.spring-start:03-01}") private String springStart;
    @Value("${timetable.term.summer-start:06-21}") private String summerStart;
    @Value("${timetable.term.fall-start:09-01}") private String fallStart;
    @Value("${timetable.term.winter-start:12-21}") private String winterStart;
    @Value("${timetable.meeting-check-minutes:120}") private int meetingCheckMinutes;

    private FreeTimeCalculator.Rules rules;
    private SemesterCalendar.TermStarts termStarts;

    @PostConstruct
    void init() {
        rules = new FreeTimeCalculator.Rules(LocalTime.parse(weekdayStart), LocalTime.parse(weekdayEnd),
                LocalTime.parse(weekendStart), LocalTime.parse(weekendEnd), unitMinutes);
        termStarts = new SemesterCalendar.TermStarts(monthDay(springStart), monthDay(summerStart), monthDay(fallStart), monthDay(winterStart));
    }

    @Override
    public FreeTimeResDto freeTimeOf(Long memberNo, int year, String term) {
        String t = term == null ? "" : term.strip().toUpperCase(Locale.ROOT);
        if (year < TimetableServiceImpl.MIN_YEAR || year > TimetableServiceImpl.MAX_YEAR) throw new TimetableException("연도가 올바르지 않아요.");
        if (!TimetableSemester.TERMS.contains(t)) throw new TimetableException("학기가 올바르지 않아요.");

        boolean hasTimetable = semesterRepository.existsByMemberNoAndYearAndTerm(memberNo, year, t);
        List<BusySlot> busy = hasTimetable ? courseTimeRepository.findBusySlots(memberNo, year, t) : List.of();
        Map<Integer, List<FreeTimeCalculator.Interval>> free = FreeTimeCalculator.compute(busy, rules);

        List<FreeTimeResDto.Day> days = free.entrySet().stream()
                .map(e -> new FreeTimeResDto.Day(e.getKey(), e.getValue().stream().map(i -> new FreeTimeResDto.Range(i.start(), i.end())).toList()))
                .toList();
        FreeTimeResDto.Rules r = new FreeTimeResDto.Rules(rules.weekdayStart(), rules.weekdayEnd(), rules.weekendStart(), rules.weekendEnd(), rules.unitMinutes());
        return new FreeTimeResDto(year, t, hasTimetable, r, days);
    }

    @Override
    public SemesterCalendar.YearTerm termOf(LocalDate date) {
        return SemesterCalendar.termOf(date, termStarts);
    }

    @Override
    public ClassCheck hasClassAt(Long memberNo, LocalDateTime start, int minutes) {
        SemesterCalendar.YearTerm yt = SemesterCalendar.termOf(start.toLocalDate(), termStarts);
        if (!semesterRepository.existsByMemberNoAndYearAndTerm(memberNo, yt.year(), yt.term())) {
            return new ClassCheck(false, false);
        }
        return new ClassCheck(true, overlaps(courseTimeRepository.findBusySlots(memberNo, yt.year(), yt.term()), start, minutes));
    }

    @Override
    public Map<LocalDateTime, Boolean> classAtMeetings(Long memberNo, Collection<LocalDateTime> starts) {
        Map<SemesterCalendar.YearTerm, List<LocalDateTime>> byTerm = new LinkedHashMap<>();
        for (LocalDateTime s : starts) {
            byTerm.computeIfAbsent(SemesterCalendar.termOf(s.toLocalDate(), termStarts), k -> new ArrayList<>()).add(s);
        }
        Map<LocalDateTime, Boolean> result = new HashMap<>();      // null 값을 넣으려고 HashMap
        byTerm.forEach((yt, list) -> {
            if (!semesterRepository.existsByMemberNoAndYearAndTerm(memberNo, yt.year(), yt.term())) {
                list.forEach(s -> result.put(s, null));
                return;
            }
            List<BusySlot> busy = courseTimeRepository.findBusySlots(memberNo, yt.year(), yt.term());
            list.forEach(s -> result.put(s, overlaps(busy, s, meetingCheckMinutes)));
        });
        return result;
    }

    // [start, start+minutes)와 수업 [시작, 끝)이 같은 요일에 겹치는지 (메모리에서만, 쿼리 없음)
    private static boolean overlaps(List<BusySlot> busy, LocalDateTime start, int minutes) {
        int day = start.getDayOfWeek().getValue();
        int from = start.getHour() * 60 + start.getMinute();
        int to = Math.min(from + minutes, 24 * 60);          // 자정을 넘기면 그날 끝까지만
        return busy.stream()
                .filter(b -> b.dayOfWeek() == day)
                .anyMatch(b -> minutes(b.start()) < to && from < minutes(b.end()));
    }

    @Override
    public ClassCheck hasClassAtMeeting(Long memberNo, LocalDateTime start) {
        return hasClassAt(memberNo, start, meetingCheckMinutes);
    }

    private static int minutes(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }

    private static MonthDay monthDay(String value) {
        return MonthDay.parse("--" + value.strip());
    }
}
