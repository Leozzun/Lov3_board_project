package web.mvc.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import web.mvc.dto.timetable.CourseDraftDto;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// U4-5: 사진에서 칸 그대로 옮긴 표(header·rows) → 요일·시각 계산 → 같은 과목 합치기 (TimetableDraftParser.parse 경유)
class TimetableGridParserTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String SW = "현장S/W개발\n조동일\n남관 212호\nIT서버실습실";
    private static final String ALGO = "실무 알고리즘 응용\n강성관\n남관 212호\nIT서버실습실";
    private static final String SEMINAR = "IT신기술세미나\n안해리\n남관 212호\nIT서버실습실";

    // 플레이그라운드에서 Haiku 4.5가 실제로 옮겨 적은 결과와 같은 표
    private static List<List<String>> realRows(String sw, String algo, String seminar) {
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("1", "", "", "", "", "", ""));
        rows.add(List.of("2\n18:20~19:05", "", sw, "", "", "", ""));
        rows.add(List.of("3\n19:10~19:55", "", sw, algo, seminar, "", ""));
        rows.add(List.of("4\n20:00~20:45", "", sw, algo, seminar, "", ""));
        rows.add(List.of("5\n20:50~21:35", "", sw, algo, seminar, "", ""));
        rows.add(List.of("6", "", "", "", "", "", ""));
        rows.add(List.of("7", "", "", "", "", "", ""));
        rows.add(List.of("8", "", "", "", "", "", ""));
        return rows;
    }

    private static TimetableDraftParser.Result parse(List<String> header, List<List<String>> rows) throws Exception {
        return TimetableDraftParser.parse(MAPPER.writeValueAsString(Map.of("header", header, "rows", rows)), 15);
    }

    private static final List<String> HEADER = List.of("시간", "월", "화", "수", "목", "금", "토");

    private static void assertCourse(CourseDraftDto c, String name, String professor, int day, String start, String end) {
        assertThat(c.getName()).isEqualTo(name);
        assertThat(c.getProfessor()).isEqualTo(professor);
        assertThat(c.getRoom()).isEqualTo("남관 212호");                       // 강의실은 첫 줄만
        assertThat(c.getTimes()).singleElement().satisfies(t -> {
            assertThat(t.getDayOfWeek()).isEqualTo(day);
            assertThat(t.getStartTime()).isEqualTo(LocalTime.parse(start));
            assertThat(t.getEndTime()).isEqualTo(LocalTime.parse(end));
        });
        assertThat(c.getProblems()).isEmpty();
    }

    @Test
    void 실제_포털_캡처_표는_요일과_시각이_맞게_한_덩어리로() throws Exception {
        TimetableDraftParser.Result r = parse(HEADER, realRows(SW, ALGO, SEMINAR));
        assertThat(r.checkDays()).isFalse();
        assertThat(r.courses()).hasSize(3);
        assertCourse(r.courses().get(0), "현장S/W개발", "조동일", 2, "18:20", "21:35");
        assertCourse(r.courses().get(1), "실무 알고리즘 응용", "강성관", 3, "19:10", "21:35");      // '관'으로 끝나는 이름도 교수
        assertCourse(r.courses().get(2), "IT신기술세미나", "안해리", 4, "19:10", "21:35");
    }

    @Test
    void 칸_안이_슬래시로_구분돼도_같은_결과() throws Exception {
        TimetableDraftParser.Result r = parse(HEADER, realRows(SW.replace("\n", " / "), ALGO.replace("\n", " / "), SEMINAR.replace("\n", " / ")));
        assertThat(r.courses()).hasSize(3);
        assertCourse(r.courses().get(0), "현장S/W개발", "조동일", 2, "18:20", "21:35");          // 과목 이름 안의 'S/W'는 안 쪼갬
        assertCourse(r.courses().get(2), "IT신기술세미나", "안해리", 4, "19:10", "21:35");
    }

    @Test
    void 행의_칸_수가_header보다_적으면_계산은_하되_요일_확인_경고() throws Exception {
        List<List<String>> rows = realRows(SW, ALGO, SEMINAR);
        rows.set(3, List.of("4\n20:00~20:45", SW, ALGO, SEMINAR, "", ""));         // 빈 월요일 칸을 건너뛴 행 (6칸)
        TimetableDraftParser.Result r = parse(HEADER, rows);
        assertThat(r.checkDays()).isTrue();
        assertThat(r.courses()).isNotEmpty();
    }

    @Test
    void header에_요일이_없거나_순서가_이상하면_경고() throws Exception {
        TimetableDraftParser.Result none = parse(List.of("시간", "A", "B", "C", "D", "E", "F"), realRows(SW, ALGO, SEMINAR));
        assertThat(none.checkDays()).isTrue();
        assertThat(none.courses()).isEmpty();                                       // 요일을 모르면 과목을 못 만듦

        TimetableDraftParser.Result gap = parse(List.of("시간", "월", "화", "목", "금", "토", "일"), realRows(SW, ALGO, SEMINAR));
        assertThat(gap.checkDays()).isTrue();                                       // 수요일이 빠짐

        TimetableDraftParser.Result english = parse(List.of("Time", "MON", "Tue", "WED", "Thursday", "FRI", "SAT"), realRows(SW, ALGO, SEMINAR));
        assertThat(english.checkDays()).isFalse();
        assertThat(english.courses().get(0).getTimes().get(0).getDayOfWeek()).isEqualTo(2);
    }

    @Test
    void 시각_없이_교시만_있으면_periods로_합침() throws Exception {
        List<List<String>> rows = new ArrayList<>();
        for (int p = 1; p <= 5; p++) rows.add(List.of(p + "교시", "", p >= 2 ? "현장S/W개발\n조동일" : "", "", "", "", ""));
        TimetableDraftParser.Result r = parse(HEADER, rows);
        CourseDraftDto c = r.courses().get(0);
        assertThat(c.getTimes()).isEmpty();
        assertThat(c.getPeriods()).isEqualTo("화 2-5");
        assertThat(c.getProblems()).containsExactly("교시만 있어서 시간을 못 넣었어요. '교시 → 시각'으로 채워 주세요.");
    }

    @Test
    void 시각_구분은_물결_하이픈_대시_모두() throws Exception {
        List<List<String>> rows = List.of(
                List.of("1 09:00-09:50", "자료구조", "", "", "", "", ""),
                List.of("2 10:00–10:50", "자료구조", "", "", "", "", ""));
        CourseDraftDto c = parse(HEADER, rows).courses().get(0);
        assertThat(c.getTimes()).singleElement().satisfies(t -> {
            assertThat(t.getDayOfWeek()).isEqualTo(1);
            assertThat(t.getStartTime()).isEqualTo(LocalTime.of(9, 0));
            assertThat(t.getEndTime()).isEqualTo(LocalTime.of(10, 50));
        });
    }

    @Test
    void 표가_아니면_courses_형식을_그대로() throws Exception {
        String json = "{\"header\":[],\"rows\":[],\"courses\":[{\"name\":\"자료구조\",\"times\":[{\"day\":\"MON\",\"start\":\"09:00\",\"end\":\"10:15\"}]}]}";
        TimetableDraftParser.Result r = TimetableDraftParser.parse(json, 15);
        assertThat(r.checkDays()).isFalse();
        assertThat(r.courses()).singleElement().satisfies(c -> assertThat(c.getTimes().get(0).getDayOfWeek()).isEqualTo(1));
    }
}
