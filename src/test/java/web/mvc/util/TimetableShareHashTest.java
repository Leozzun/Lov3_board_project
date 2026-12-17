package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.util.TimetableShareHash.Course;
import web.mvc.util.TimetableShareHash.Slot;

import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 시간표 공유: 같은 시간표 판별 (SPEC 7-6)
class TimetableShareHashTest {

    private static Slot slot(int day, String start, String end) {
        return new Slot(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    private static Course course(String name, String room, Slot... times) {
        return new Course(name, room, List.of(times));
    }

    private static String hash(Course... courses) {
        return TimetableShareHash.of(List.of(courses));
    }

    private static final Course A = course("자료구조", "공학관 101", slot(1, "09:00", "10:15"), slot(3, "09:00", "10:15"));
    private static final Course B = course("Web Programming", null, slot(2, "13:00", "15:00"));

    @Test
    void 과목_시간대_순서와_공백_대소문자_전각은_무관() {
        String h = hash(A, B);
        assertThat(h).matches("[0-9a-f]{64}");
        assertThat(hash(B, A)).isEqualTo(h);
        assertThat(hash(course("web programming", "  ", slot(2, "13:00", "15:00")),
                course("자료 구조", "공학관１０１", slot(3, "09:00", "10:15"), slot(1, "09:00", "10:15")))).isEqualTo(h);
    }

    @Test
    void 이름_요일_시간_강의실이_하나라도_다르면_다름() {
        String h = hash(A, B);
        assertThat(hash(A)).isNotEqualTo(h);
        assertThat(hash(A, course("Web Programming 2", null, slot(2, "13:00", "15:00")))).isNotEqualTo(h);
        assertThat(hash(A, course("Web Programming", null, slot(4, "13:00", "15:00")))).isNotEqualTo(h);
        assertThat(hash(A, course("Web Programming", null, slot(2, "13:00", "15:05")))).isNotEqualTo(h);
        assertThat(hash(A, course("Web Programming", "201", slot(2, "13:00", "15:00")))).isNotEqualTo(h);
    }

    @Test
    void 쉬는_시간_15분_이하는_한_덩어리로_봄() {
        String whole = hash(course("실습", "301", slot(2, "10:00", "12:50")));
        assertThat(hash(course("실습", "301", slot(2, "12:00", "12:50"), slot(2, "10:00", "10:50"), slot(2, "11:00", "11:50")))).isEqualTo(whole);
        assertThat(hash(course("실습", "301", slot(2, "10:00", "10:50")), course("실습", "301", slot(2, "11:00", "12:50")))).isEqualTo(whole);
        assertThat(hash(course("실습", "301", slot(2, "10:00", "11:00"), slot(2, "11:20", "12:50")))).isNotEqualTo(whole);   // 20분
        assertThat(hash(course("실습", "301", slot(2, "10:00", "10:50")), course("다른 실습", "301", slot(2, "11:00", "12:50")))).isNotEqualTo(whole);
    }

    @Test
    void 시간_없는_과목도_비교에_들어가고_빈_시간표는_null() {
        assertThat(hash(A, course("온라인 교양", null))).isNotEqualTo(hash(A));
        assertThat(hash(A, course("온라인 교양", null), course("온라인교양", ""))).isEqualTo(hash(A, course("온라인 교양", null)));
        assertThat(TimetableShareHash.of(List.of())).isNull();
        assertThat(TimetableShareHash.of(null)).isNull();
    }

    @Test
    void 이름과_강의실의_경계가_섞이지_않음() {
        assertThat(hash(course("가", "나다", slot(1, "09:00", "10:00")))).isNotEqualTo(hash(course("가나", "다", slot(1, "09:00", "10:00"))));
        assertThat(hash(course("가\u001F나", null))).isNotEqualTo(hash(course("가", "나")));
    }
}
