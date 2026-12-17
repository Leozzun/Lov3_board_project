package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.util.TimetableShareHash.Course;
import web.mvc.util.TimetableShareHash.Slot;

import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 우리 과 시간표·과목 목록: 같은 시간표·과목 판별 (SPEC 7-6)
class TimetableShareHashTest {

    private static Slot slot(int day, String start, String end) {
        return new Slot(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    private static Course course(String name, Slot... times) {
        return new Course(name, List.of(times));
    }

    private static String hash(Course... courses) {
        return TimetableShareHash.of(List.of(courses));
    }

    private static final Course A = course("자료구조", slot(1, "09:00", "10:15"), slot(3, "09:00", "10:15"));
    private static final Course B = course("Web Programming", slot(2, "13:00", "15:00"));

    @Test
    void 과목_시간대_순서와_공백_대소문자_전각은_무관() {
        String h = hash(A, B);
        assertThat(h).matches("[0-9a-f]{64}");
        assertThat(hash(B, A)).isEqualTo(h);
        assertThat(hash(course("web programming", slot(2, "13:00", "15:00")),
                course("자료 구조", slot(3, "09:00", "10:15"), slot(1, "09:00", "10:15")))).isEqualTo(h);
    }

    @Test
    void 이름_요일_시간이_하나라도_다르면_다름() {
        String h = hash(A, B);
        assertThat(hash(A)).isNotEqualTo(h);
        assertThat(hash(A, course("Web Programming 2", slot(2, "13:00", "15:00")))).isNotEqualTo(h);
        assertThat(hash(A, course("Web Programming", slot(4, "13:00", "15:00")))).isNotEqualTo(h);
        assertThat(hash(A, course("Web Programming", slot(2, "13:00", "15:05")))).isNotEqualTo(h);
    }

    @Test
    void 쉬는_시간_15분_이하는_한_덩어리로_봄() {
        String whole = hash(course("실습", slot(2, "10:00", "12:50")));
        assertThat(hash(course("실습", slot(2, "12:00", "12:50"), slot(2, "10:00", "10:50"), slot(2, "11:00", "11:50")))).isEqualTo(whole);
        assertThat(hash(course("실습", slot(2, "10:00", "10:50")), course("실습", slot(2, "11:00", "12:50")))).isEqualTo(whole);
        assertThat(hash(course("실습", slot(2, "10:00", "11:00"), slot(2, "11:20", "12:50")))).isNotEqualTo(whole);   // 20분
        assertThat(hash(course("실습", slot(2, "10:00", "10:50")), course("다른 실습", slot(2, "11:00", "12:50")))).isNotEqualTo(whole);
    }

    @Test
    void 시간_없는_과목도_비교에_들어가고_빈_시간표는_null() {
        assertThat(hash(A, course("온라인 교양"))).isNotEqualTo(hash(A));
        assertThat(hash(A, course("온라인 교양"), course("온라인교양"))).isEqualTo(hash(A, course("온라인 교양")));
        assertThat(TimetableShareHash.of(List.of())).isNull();
        assertThat(TimetableShareHash.of(null)).isNull();
    }

    @Test
    void 이름과_시간의_경계가_섞이지_않음() {
        assertThat(hash(course("가\u001F1\u001F540\u001F600"))).isNotEqualTo(hash(course("가", slot(1, "09:00", "10:00"))));
        assertThat(hash(course("가"), course("나"))).isNotEqualTo(hash(course("가\u001E나")));
    }

    @Test
    void 과목_비교값은_과목_하나짜리_시간표와_같고_검색_이름은_칸에_맞춤() {
        assertThat(TimetableShareHash.courseKey(A)).isEqualTo(hash(A)).isNotEqualTo(TimetableShareHash.courseKey(B));
        assertThat(TimetableShareHash.nameKey(" Ｗeb  Programming ")).isEqualTo("webprogramming");
        assertThat(TimetableShareHash.nameKey("㈜".repeat(50))).hasSize(60);               // 전각을 풀면 150자
    }

    // 규칙을 바꾸면 이 값이 달라짐 → VERSION을 올리고(저장된 값이 다시 계산됨) 여기도 새 값으로
    @Test
    void 규칙이_바뀌면_VERSION도_올려야_함() {
        assertThat(TimetableShareHash.VERSION).isEqualTo(2);
        assertThat(hash(A, B)).isEqualTo("a41a7afa2b068a64c54b05ffc6ab5d42cb41cfa57c17866d7a627b617441252f");
    }
}
