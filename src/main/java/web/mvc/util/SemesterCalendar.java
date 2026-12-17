package web.mvc.util;

import web.mvc.domain.TimetableSemester;

import java.time.LocalDate;
import java.time.MonthDay;

/**
 * 날짜 → 기본 학기 (순수 함수, U4-1, SPEC 7-5)
 * - 3~8월: 그해 1학기(SPRING)
 * - 9~12월: 그해 2학기(FALL)
 * - 1~2월: 전년도 2학기(FALL) (예: 2027-01-15 → 2026 FALL)
 * 계절학기는 기본 학기로 잡지 않음 (화면에서 직접 고름)
 *
 * termOf: 날짜가 실제로 속한 학기 (U4-2, 미팅 경고처럼 그 날짜의 수업을 볼 때). 계절학기 포함, 기간은 설정값
 * - 학기 시작일 4개만 받고, 다음 학기 시작 전날까지가 그 학기 (기본: 1학기 3/1~6/20, 여름 6/21~8/31, 2학기 9/1~12/20, 겨울 12/21~2월 말일)
 * - 1월 1일 ~ 1학기 시작 전날은 전년도 겨울 계절학기
 */
public final class SemesterCalendar {

    private SemesterCalendar() {
    }

    public record YearTerm(int year, String term) {
    }

    // 학기 시작일 (1학기 < 여름 < 2학기 < 겨울 순서, 같은 해 안)
    public record TermStarts(MonthDay spring, MonthDay summer, MonthDay fall, MonthDay winter) {
    }

    public static YearTerm termOf(LocalDate date, TermStarts starts) {
        MonthDay md = MonthDay.from(date);
        if (!md.isBefore(starts.winter())) return new YearTerm(date.getYear(), TimetableSemester.TERM_WINTER);
        if (!md.isBefore(starts.fall())) return new YearTerm(date.getYear(), TimetableSemester.TERM_FALL);
        if (!md.isBefore(starts.summer())) return new YearTerm(date.getYear(), TimetableSemester.TERM_SUMMER);
        if (!md.isBefore(starts.spring())) return new YearTerm(date.getYear(), TimetableSemester.TERM_SPRING);
        return new YearTerm(date.getYear() - 1, TimetableSemester.TERM_WINTER);
    }

    // (year, term)이 base보다 앞선 학기인지 (같은 해 안에서는 1학기 < 여름 < 2학기 < 겨울)
    public static boolean isBefore(int year, String term, YearTerm base) {
        if (year != base.year()) return year < base.year();
        return TimetableSemester.TERMS.indexOf(term) < TimetableSemester.TERMS.indexOf(base.term());
    }

    public static YearTerm currentOf(LocalDate date) {
        int month = date.getMonthValue();
        if (month <= 2) return new YearTerm(date.getYear() - 1, TimetableSemester.TERM_FALL);
        if (month <= 8) return new YearTerm(date.getYear(), TimetableSemester.TERM_SPRING);
        return new YearTerm(date.getYear(), TimetableSemester.TERM_FALL);
    }
}
