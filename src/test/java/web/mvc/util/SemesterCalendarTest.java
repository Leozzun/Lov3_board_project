package web.mvc.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.MonthDay;

import static org.assertj.core.api.Assertions.assertThat;

// U4-1: 날짜 → 기본 학기 (1~2월 전년도 2학기, 3~8월 1학기, 9~12월 2학기)
class SemesterCalendarTest {

    private static String of(String date) {
        SemesterCalendar.YearTerm yt = SemesterCalendar.currentOf(LocalDate.parse(date));
        return yt.year() + " " + yt.term();
    }

    @Test
    void 연도_경계() {
        assertThat(of("2027-01-01")).isEqualTo("2026 FALL");
        assertThat(of("2027-01-15")).isEqualTo("2026 FALL");
        assertThat(of("2027-02-28")).isEqualTo("2026 FALL");     // 2월 말일 (평년)
        assertThat(of("2028-02-29")).isEqualTo("2027 FALL");     // 2월 말일 (윤년)
        assertThat(of("2027-03-01")).isEqualTo("2027 SPRING");
        assertThat(of("2027-08-31")).isEqualTo("2027 SPRING");
        assertThat(of("2027-09-01")).isEqualTo("2027 FALL");
        assertThat(of("2026-12-31")).isEqualTo("2026 FALL");
    }

    private static final SemesterCalendar.TermStarts STARTS = new SemesterCalendar.TermStarts(
            MonthDay.of(3, 1), MonthDay.of(6, 21), MonthDay.of(9, 1), MonthDay.of(12, 21));

    private static String termOf(String date) {
        SemesterCalendar.YearTerm yt = SemesterCalendar.termOf(LocalDate.parse(date), STARTS);
        return yt.year() + " " + yt.term();
    }

    // U4-2: 날짜가 실제로 속한 학기 (계절학기 포함, 다음 학기 시작 전날까지)
    @Test
    void 날짜가_속한_학기_경계() {
        assertThat(termOf("2027-01-01")).isEqualTo("2026 WINTER");
        assertThat(termOf("2027-02-28")).isEqualTo("2026 WINTER");
        assertThat(termOf("2028-02-29")).isEqualTo("2027 WINTER");
        assertThat(termOf("2027-03-01")).isEqualTo("2027 SPRING");
        assertThat(termOf("2027-06-20")).isEqualTo("2027 SPRING");
        assertThat(termOf("2027-06-21")).isEqualTo("2027 SUMMER");
        assertThat(termOf("2027-08-31")).isEqualTo("2027 SUMMER");
        assertThat(termOf("2027-09-01")).isEqualTo("2027 FALL");
        assertThat(termOf("2027-12-20")).isEqualTo("2027 FALL");
        assertThat(termOf("2027-12-21")).isEqualTo("2027 WINTER");
        assertThat(termOf("2027-12-31")).isEqualTo("2027 WINTER");
    }
}
