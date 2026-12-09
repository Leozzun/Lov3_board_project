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
    private static final String SW = "현장S/W개발\n가교수\n남관 212호\nIT서버실습실";
    private static final String ALGO = "실무 알고리즘 응용\n나교관\n남관 212호\nIT서버실습실";
    private static final String SEMINAR = "IT신기술세미나\n다교수\n남관 212호\nIT서버실습실";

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
        assertCourse(r.courses().get(0), "현장S/W개발", "가교수", 2, "18:20", "21:35");
        assertCourse(r.courses().get(1), "실무 알고리즘 응용", "나교관", 3, "19:10", "21:35");      // '관'으로 끝나는 이름도 교수
        assertCourse(r.courses().get(2), "IT신기술세미나", "다교수", 4, "19:10", "21:35");
    }

    @Test
    void 칸_안이_슬래시로_구분돼도_같은_결과() throws Exception {
        TimetableDraftParser.Result r = parse(HEADER, realRows(SW.replace("\n", " / "), ALGO.replace("\n", " / "), SEMINAR.replace("\n", " / ")));
        assertThat(r.courses()).hasSize(3);
        assertCourse(r.courses().get(0), "현장S/W개발", "가교수", 2, "18:20", "21:35");          // 과목 이름 안의 'S/W'는 안 쪼갬
        assertCourse(r.courses().get(2), "IT신기술세미나", "다교수", 4, "19:10", "21:35");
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
        for (int p = 1; p <= 5; p++) rows.add(List.of(p + "교시", "", p >= 2 ? "현장S/W개발\n가교수" : "", "", "", "", ""));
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

    // ---- 고려대 캡처 (2026-12-09): 칸 안 줄 순서가 과목코드 → 과목명 → 강의실 → 교수 ----

    private static TimetableDraftParser.Result parseObjects(List<String> header, List<List<Object>> rows) throws Exception {
        return TimetableDraftParser.parse(MAPPER.writeValueAsString(Map.of("header", header, "rows", rows)), 15);
    }

    private static List<List<Object>> koreaGrid(Object cell) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("1\n09:00~10:15", "", cell, "", cell, "", ""));
        rows.add(List.of("2\n10:30~11:45", "", "", "", "", "", ""));
        return rows;
    }

    private static void assertPhilosophy(TimetableDraftParser.Result r) {
        assertThat(r.checkDays()).isFalse();
        assertThat(r.courses()).singleElement().satisfies(c -> {
            assertThat(c.getName()).isEqualTo("동양철학입문");
            assertThat(c.getProfessor()).isEqualTo("사교수");
            assertThat(c.getRoom()).isEqualTo("교양관 210");
            assertThat(c.getTimes()).extracting(t -> t.getDayOfWeek()).containsExactly(2, 4);
        });
    }

    @Test
    void 고려대_격자_칸이_객체로_오면_AI가_나눈_값을_그대로() throws Exception {
        Map<String, Object> cell = new java.util.HashMap<>();
        cell.put("code", "PHIL154 - 04");
        cell.put("name", "동양철학입문");
        cell.put("professor", "사교수");
        cell.put("room", "교양관 210");
        assertPhilosophy(parseObjects(HEADER, koreaGrid(cell)));
    }

    @Test
    void 고려대_격자_칸이_문자열이면_과목코드_줄은_버리고_순서와_상관없이_교수_강의실() throws Exception {
        assertPhilosophy(parseObjects(HEADER, koreaGrid("PHIL154 - 04\n동양철학입문\n교양관 210\n사교수")));
        assertPhilosophy(parseObjects(HEADER, koreaGrid("PHIL154 - 04 / 동양철학입문 / 교양관 210 / 사교수")));
    }

    @Test
    void 객체_칸의_name이_과목코드_모양이면_다른_값에서_과목명을_찾음() throws Exception {
        Map<String, Object> swapped = new java.util.HashMap<>();
        swapped.put("code", "동양철학입문");                                           // AI가 code와 name을 바꿔 적음
        swapped.put("name", "PHIL154 - 04");
        swapped.put("professor", "사교수");
        swapped.put("room", "교양관 210");
        assertPhilosophy(parseObjects(HEADER, koreaGrid(swapped)));
    }

    @Test
    void 과목코드_모양() {
        assertThat(TimetableGridParser.isCode("PHIL154 - 04")).isTrue();
        assertThat(TimetableGridParser.isCode("BUSS416-00")).isTrue();
        assertThat(TimetableGridParser.isCode("COSE101")).isTrue();
        assertThat(TimetableGridParser.isCode("동양철학입문")).isFalse();
        assertThat(TimetableGridParser.isCode("Topic Course")).isFalse();
        assertThat(TimetableGridParser.isCode("교양관 210")).isFalse();
        assertThat(TimetableGridParser.isCode("IT신기술세미나")).isFalse();
    }

    // 고려대 "희망과목 내역" (한 행 = 한 과목)
    private static void assertKoreaList(TimetableDraftParser.Result r) {
        assertThat(r.checkDays()).isFalse();
        assertThat(r.courses()).hasSize(3);
        CourseDraftDto law = r.courses().get(0);
        assertThat(law.getName()).isEqualTo("상법");
        assertThat(law.getPeriods()).isEqualTo("금 2-4");
        assertThat(law.getRoom()).isEqualTo("법학관신관 201호");
        assertThat(law.getProfessor()).isEqualTo("아교수");
        assertThat(law.getCredit()).isEqualByComparingTo("3");
        CourseDraftDto phil = r.courses().get(1);
        assertThat(phil.getName()).isEqualTo("동양철학입문");
        assertThat(phil.getPeriods()).isEqualTo("화 1, 목 1");
        assertThat(phil.getRoom()).isEqualTo("교양관 210호");
        CourseDraftDto topic = r.courses().get(2);
        assertThat(topic.getName()).isEqualTo("Topic Course");
        assertThat(topic.getPeriods()).isEqualTo("목 7-9");
        assertThat(topic.getRoom()).isEqualTo("현차관 B202호");
    }

    @Test
    void 고려대_목록형이_courses로_오면_그대로() throws Exception {
        String json = """
                {"header":[],"rows":[],"courses":[
                 {"name":"상법","professor":"아교수","room":"법학관신관 201호","credit":3,"times":[],"periods":"금 2-4"},
                 {"name":"동양철학입문","professor":"사교수","room":"교양관 210호","credit":"3(3)","times":[],"periods":"화 1, 목 1"},
                 {"name":"Topic Course","professor":null,"room":"현차관 B202호","credit":3,"times":[],"periods":"목 7-9"}]}""";
        assertKoreaList(TimetableDraftParser.parse(json, 15));
    }

    @Test
    void 고려대_목록형이_header_rows로_와도_열_이름으로_과목을_만듦() throws Exception {
        List<String> header = List.of("학수번호", "분반", "이수구분", "교과목명", "담당교수", "학점(시간)", "강의시간/강의실");
        List<List<String>> rows = List.of(
                List.of("LAW2041", "01", "전공선택", "상법", "아교수", "3(3)", "금(2-4) 법학관신관 201호"),
                List.of("PHIL154", "04", "교양", "동양철학입문", "사교수", "3(3)", "화(1) 교양관 210호 / 목(1) 교양관 210호"),
                List.of("BUSS416", "00", "전공선택", "Topic Course", "", "3(3)", "목(7-9) 현차관 B202호"));
        assertKoreaList(parse(header, rows));
    }

    @Test
    void 목록형_강의시간이_시각이면_times로() throws Exception {
        List<String> header = List.of("과목명", "교수", "학점", "강의시간", "강의실");
        List<List<String>> rows = List.of(List.of("자료구조", "홍길동", "3", "월 09:00-10:15, 수 9:00~10:15", "공학관 101"));
        CourseDraftDto c = parse(header, rows).courses().get(0);
        assertThat(c.getRoom()).isEqualTo("공학관 101");
        assertThat(c.getTimes()).extracting(t -> t.getDayOfWeek()).containsExactly(1, 3);
        assertThat(c.getTimes().get(1).getStartTime()).isEqualTo(LocalTime.of(9, 0));
    }

    // ---- 신구대 두 번째 캡처 (2026-12-10): 머리글 시간·월~금 + 오른쪽 끝 잘린 열, 과목이 하루씩 오른쪽으로 밀렸던 표 ----

    private static final String ENG = "IT영어이해\n라교수\n남관 409호\n기본소생술(BLS)실습실";
    private static final String FW = "애플리케이션프레임워크\n가교수\n남관 412호\nIT IoT 실습실";
    private static final String APP = "IT응용\n다교수\n남관 403호\nIT 데이터베이스 실습실";
    private static final String UI = "프로젝트UI개선\n마교수\n남관 413호\nIT웹프로그래밍실습실";
    private static final String PKG = "프로젝트패키징(캡스톤디자인)\n바교수\n남관 111호\nPBL Room";
    private static final String[] TIMES = {"1", "2\n09:55~10:45", "3\n10:50~11:40", "4\n11:45~12:35", "5",
            "6\n13:35~14:25", "7\n14:30~15:20", "8\n15:25~16:15", "9\n16:20~17:10"};

    // 행마다 [시간, 월, 화, 수, 목, 금] (+ 잘린 열 "")
    private static List<List<Object>> shinguRows(boolean cutColumn) {
        List<List<Object>> rows = new ArrayList<>();
        for (int p = 1; p <= 9; p++) {
            List<Object> row = new ArrayList<>();
            row.add(TIMES[p - 1]);
            row.add(p >= 6 && p <= 8 ? APP : "");
            row.add(p >= 6 && p <= 8 ? UI : "");
            row.add(p >= 2 && p <= 4 ? ENG : p >= 6 ? PKG : "");
            row.add(p >= 2 && p <= 4 ? FW : "");
            row.add("");
            if (cutColumn) row.add("");
            rows.add(row);
        }
        return rows;
    }

    private static final List<String> SHINGU_HEADER = List.of("시간", "월", "화", "수", "목", "금", "");

    private static void assertShingu(TimetableDraftParser.Result r) {
        assertThat(r.courses()).extracting(CourseDraftDto::getName)
                .containsExactly("IT영어이해", "애플리케이션프레임워크", "IT응용", "프로젝트UI개선", "프로젝트패키징(캡스톤디자인)");
        Map<String, int[]> expected = Map.of(                                                   // 요일, 시작·끝(분)
                "IT영어이해", new int[]{3, 9 * 60 + 55, 12 * 60 + 35},
                "애플리케이션프레임워크", new int[]{4, 9 * 60 + 55, 12 * 60 + 35},
                "IT응용", new int[]{1, 13 * 60 + 35, 16 * 60 + 15},
                "프로젝트UI개선", new int[]{2, 13 * 60 + 35, 16 * 60 + 15},
                "프로젝트패키징(캡스톤디자인)", new int[]{3, 13 * 60 + 35, 17 * 60 + 10});
        for (CourseDraftDto c : r.courses()) {
            int[] e = expected.get(c.getName());
            assertThat(c.getTimes()).as(c.getName()).singleElement().satisfies(t -> {
                assertThat(t.getDayOfWeek()).as(c.getName()).isEqualTo(e[0]);
                assertThat(t.getStartTime()).isEqualTo(LocalTime.of(e[1] / 60, e[1] % 60));
                assertThat(t.getEndTime()).isEqualTo(LocalTime.of(e[2] / 60, e[2] % 60));
            });
        }
        assertThat(r.courses().get(0).getProfessor()).isEqualTo("라교수");
        assertThat(r.courses().get(0).getRoom()).isEqualTo("남관 409호");
    }

    @Test
    void 신구대_잘린_열까지_있는_원문은_요일이_맞고_경고_없음() throws Exception {
        TimetableDraftParser.Result r = parseObjects(SHINGU_HEADER, shinguRows(true));
        assertShingu(r);
        assertThat(r.checkDays()).isFalse();
        assertThat(parseObjects(SHINGU_HEADER, shinguRows(false)).checkDays()).isFalse();   // 잘린 열 칸을 안 적어도 경고 없음
    }

    @Test
    void 신구대_행_맨_앞에_빈_칸이_하나_더_들어가면_한_칸_당기고_경고() throws Exception {
        List<List<Object>> rows = shinguRows(false);
        rows.forEach(row -> row.add(0, ""));
        TimetableDraftParser.Result r = parseObjects(SHINGU_HEADER, rows);
        assertShingu(r);
        assertThat(r.checkDays()).isTrue();
    }

    @Test
    void 신구대_시간_칸을_두_칸으로_나누면_합치고_경고() throws Exception {
        List<List<Object>> rows = shinguRows(false);
        for (List<Object> row : rows) {
            String[] parts = ((String) row.get(0)).split("\n");
            row.set(0, parts[0]);
            row.add(1, parts.length > 1 ? parts[1] : "");
        }
        TimetableDraftParser.Result r = parseObjects(SHINGU_HEADER, rows);
        assertShingu(r);
        assertThat(r.checkDays()).isTrue();
    }

    @Test
    void 신구대_머리글에_시간이_빠지면_행의_첫_칸을_시간으로() throws Exception {
        TimetableDraftParser.Result r = parseObjects(List.of("월", "화", "수", "목", "금", ""), shinguRows(false));
        assertShingu(r);
        assertThat(r.checkDays()).isTrue();
    }

    @Test
    void 오른쪽_끝에_빈_열이_더_있으면_무시하고_경고() throws Exception {
        List<List<Object>> rows = shinguRows(true);
        rows.forEach(row -> row.add(""));
        TimetableDraftParser.Result r = parseObjects(SHINGU_HEADER, rows);
        assertShingu(r);
        assertThat(r.checkDays()).isTrue();                                       // 칸 수가 header보다 많음
    }

    @Test
    void 칸의_col이_위치와_다르면_col을_믿고_경고() throws Exception {
        List<List<Object>> rows = shinguRows(true);
        for (List<Object> row : rows) {
            // 모델이 칸을 한 칸씩 오른쪽에 적었지만 col에는 바로 위 머리글 글자를 맞게 적은 경우
            Object mon = row.get(1), tue = row.get(2), wed = row.get(3), thu = row.get(4);
            row.set(1, "");
            row.set(2, obj(mon, "월"));
            row.set(3, obj(tue, "화"));
            row.set(4, obj(wed, "수"));
            row.set(5, obj(thu, "목"));
        }
        TimetableDraftParser.Result r = parseObjects(SHINGU_HEADER, rows);
        assertShingu(r);
        assertThat(r.checkDays()).isTrue();
    }

    @Test
    void col이_요일이_아니면_위치대로() throws Exception {
        List<List<Object>> rows = shinguRows(true);
        for (List<Object> row : rows) for (int i = 1; i <= 5; i++) row.set(i, obj(row.get(i), "?"));
        TimetableDraftParser.Result r = parseObjects(SHINGU_HEADER, rows);
        assertShingu(r);
        assertThat(r.checkDays()).isFalse();
    }

    // "이름\n교수\n강의실\n…" 문자열 칸 → {"code","name","professor","room","col"} 객체 칸
    private static Object obj(Object text, String col) {
        String t = (String) text;
        if (t.isEmpty()) return "";
        String[] l = t.split("\n");
        Map<String, Object> o = new java.util.HashMap<>();
        o.put("code", null);
        o.put("name", l[0]);
        o.put("professor", l[1]);
        o.put("room", l[2]);
        o.put("col", col);
        return o;
    }
}
