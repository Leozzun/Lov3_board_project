package web.mvc.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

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
}
