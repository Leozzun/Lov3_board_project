package web.mvc.util;

import web.mvc.domain.TimetableSemester;

import java.time.LocalDate;

/**
 * 날짜 → 기본 학기 (순수 함수, U4-1, SPEC 7-5)
 * - 3~8월: 그해 1학기(SPRING)
 * - 9~12월: 그해 2학기(FALL)
 * - 1~2월: 전년도 2학기(FALL) (예: 2027-01-15 → 2026 FALL)
 * 계절학기는 기본 학기로 잡지 않음 (화면에서 직접 고름)
 */
public final class SemesterCalendar {

    private SemesterCalendar() {
    }

    public record YearTerm(int year, String term) {
    }

    public static YearTerm currentOf(LocalDate date) {
        int month = date.getMonthValue();
        if (month <= 2) return new YearTerm(date.getYear() - 1, TimetableSemester.TERM_FALL);
        if (month <= 8) return new YearTerm(date.getYear(), TimetableSemester.TERM_SPRING);
        return new YearTerm(date.getYear(), TimetableSemester.TERM_FALL);
    }
}
