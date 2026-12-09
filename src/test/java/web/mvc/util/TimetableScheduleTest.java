package web.mvc.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import web.mvc.dto.timetable.CourseDraftDto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// 2026-12-10: 강의시간 글 읽기(TimetableScheduleReader) — 고려대 목록형, 다른 학교 붙여 쓴 교시, 잘못 읽은 요일 글자, 글 붙여넣기
class TimetableScheduleTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String DAY_CHECK = "요일을 확인해 주세요.";
    private static final String PERIOD_PROBLEM = "교시만 있어서 시간을 못 넣었어요. '교시 → 시각'으로 채워 주세요.";

    // 고려대 희망과목 내역 7과목: {이름, 교수, 강의시간/강의실 칸 글자 그대로, 기대 교시, 기대 강의실}
    private static final String[][] KOREA = {
            {"Topic Course", "자교수", "목(7-9) 현차관 B202호", "목 7-9", "현차관 B202호"},
            {"동양철학입문", "사교수", "화(1) 교양관 210호\n목(1) 교양관 210호", "화 1, 목 1", "교양관 210호"},
            {"기업가치평가", "차교수", "월(2) 현차관 B205호\n수(2) 현차관 B205호", "월 2, 수 2", "현차관 B205호"},
            {"라틴아메리카와국제투자", "카교수", "화(5) 교양관 403호 / 목(5) 교양관 403호", "화 5, 목 5", "교양관 403호"},
            {"비즈니스협상(영강)", "타교수", "월(6) L-P 210호\n수(6) L-P 210호", "월 6, 수 6", "L-P 210호"},
            {"상법", "아교수", "금(2-4) 법학관신관 201호", "금 2-4", "법학관신관 201호"},
            {"형법", "파교수", "화(6) 법학관신관 501호\n목(6) 법학관신관 501호", "화 6, 목 6", "법학관신관 501호"},
    };

    // 다른 학교 개설과목 8과목 (이름·교수는 가짜): {이름, 교수, 학점, 강의시간 칸 글자 그대로, 기대 교시, 기대 강의실(null 가능)}
    private static final String[][] OTHER = {
            {"컴퓨터네트워크", "하교수", "3", "화123(이공관5층503호)", "화 1-3", "이공관5층503호"},
            {"운영체제", "박가람", "3", "목678(이공관5층503호)", "목 6-8", "이공관5층503호"},
            {"데이터베이스", "이나래", "4", "금4567(이공관5층505호)", "금 4-7", "이공관5층505호"},
            {"캡스톤디자인", "최다솜", "3", "목101112", "목 10-12", null},
            {"현장실습", "정바다", "12", "수123456789101112", "수 1-12", null},
            {"알고리즘", "한마루", "3", "월12(이공관4층401호) 수3(이공관4층401호)", "월 1-2, 수 3", "이공관4층401호"},
            {"선형대수", "오하늘", "3", "화45(이공관3층301호)", "화 4-5", "이공관3층301호"},
            {"창업과혁신", "윤보람", "2", "금89", "금 8-9", null},
    };

    private static List<CourseDraftDto> parse(Object root) throws Exception {
        return TimetableDraftParser.parse(MAPPER.writeValueAsString(root), 15).courses();
    }

    private static Map<String, Object> course(String name, String professor, Object credit, String key, String value) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("name", name);
        c.put("professor", professor);
        c.put("room", null);
        c.put("credit", credit);
        c.put("times", List.of());
        c.put("periods", null);
        if (key != null) c.put(key, value);
        return c;
    }

    private static Map<String, Object> listRoot(List<Map<String, Object>> courses) {
        return Map.of("header", List.of(), "rows", List.of(), "courses", courses);
    }

    private static void assertPeriodCourse(CourseDraftDto c, String name, String periods, String room) {
        assertThat(c.getName()).isEqualTo(name);
        assertThat(c.getPeriods()).as(name).isEqualTo(periods);
        assertThat(c.getRoom()).as(name).isEqualTo(room);
        assertThat(c.getTimes()).isEmpty();
        assertThat(c.getProblems()).as(name).contains(PERIOD_PROBLEM).doesNotContain(DAY_CHECK);
    }

    private static List<Map<String, Object>> koreaCourses(String key) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] k : KOREA) out.add(course(k[0], k[1], "3(3)", key, k[2]));
        return out;
    }

    private static void assertKorea(List<CourseDraftDto> courses) {
        assertThat(courses).hasSize(7);
        for (int i = 0; i < KOREA.length; i++) assertPeriodCourse(courses.get(i), KOREA[i][0], KOREA[i][3], KOREA[i][4]);
        assertThat(courses.get(5).getCredit()).isEqualByComparingTo("3");
    }

    @Test
    void 고려대_목록형_schedule로_오면_강의시간_글자_그대로_계산() throws Exception {
        assertKorea(parse(listRoot(koreaCourses("schedule"))));
    }

    @Test
    void 고려대_목록형_강의시간이_room에_섞여_오면_강의실만_남김() throws Exception {
        assertKorea(parse(listRoot(koreaCourses("room"))));
    }

    @Test
    void 고려대_목록형_강의시간이_교수_칸에_섞여_와도_계산() throws Exception {
        List<Map<String, Object>> courses = new ArrayList<>();
        for (String[] k : KOREA) courses.add(course(k[0], k[2], "3(3)", null, null));
        List<CourseDraftDto> r = parse(listRoot(courses));
        for (int i = 0; i < KOREA.length; i++) {
            assertThat(r.get(i).getPeriods()).isEqualTo(KOREA[i][3]);
            assertThat(r.get(i).getProfessor()).isNull();
        }
    }

    @Test
    void 잘못_읽힌_요일_글자는_보정하고_요일_확인() throws Exception {
        List<CourseDraftDto> r = parse(listRoot(List.of(
                course("Topic Course", "자교수", "3(3)", "schedule", "폭(7-9) 윤지관 B202호"),
                course("동양철학입문", "사교수", "3(3)", "room", "회(1) 교양관 210호 / 묵(1) 교양관 210호"),
                course("상법", "아교수", "3(3)", "schedule", "굼(2-4) 법학관신관 201호"))));
        assertThat(r.get(0).getPeriods()).isEqualTo("목 7-9");
        assertThat(r.get(0).getRoom()).isEqualTo("윤지관 B202호");
        assertThat(r.get(1).getPeriods()).isEqualTo("화 1, 목 1");
        assertThat(r.get(1).getRoom()).isEqualTo("교양관 210호");
        assertThat(r.get(2).getPeriods()).isEqualTo("금 2-4");
        assertThat(r).allSatisfy(c -> assertThat(c.getProblems()).contains(DAY_CHECK));
    }

    @Test
    void 요일로_못_읽는_글자_괄호_교시면_교시만_살리고_요일_확인() throws Exception {
        CourseDraftDto c = parse(listRoot(List.of(course("Topic Course", "자교수", 3, "room", "뫅(7-9) 현차관 B202호")))).get(0);
        assertThat(c.getPeriods()).isEqualTo("7-9");
        assertThat(c.getRoom()).isEqualTo("현차관 B202호");
        assertThat(c.getProblems()).contains(DAY_CHECK);
    }

    @Test
    void 다른_학교_붙여_쓴_교시() throws Exception {
        List<Map<String, Object>> courses = new ArrayList<>();
        for (String[] o : OTHER) courses.add(course(o[0], o[1], o[2], "schedule", o[3]));
        List<CourseDraftDto> r = parse(listRoot(courses));
        assertThat(r).hasSize(8);
        for (int i = 0; i < OTHER.length; i++) assertPeriodCourse(r.get(i), OTHER[i][0], OTHER[i][4], OTHER[i][5]);
    }

    @Test
    void 연속으로_안_쪼개지는_숫자는_원문을_남기고_확인() throws Exception {
        CourseDraftDto c = parse(listRoot(List.of(course("이상한과목", null, 3, "schedule", "목135(이공관5층503호)")))).get(0);
        assertThat(c.getPeriods()).isEqualTo("목135");
        assertThat(c.getProblems()).contains("교시를 읽지 못했어요. 요일·교시를 확인해 주세요.");
    }

    @Test
    void 붙여_쓴_교시_쪼개기() {
        assertThat(TimetableScheduleReader.splitConsecutive("123")).containsExactly(1, 2, 3);
        assertThat(TimetableScheduleReader.splitConsecutive("101112")).containsExactly(10, 11, 12);
        assertThat(TimetableScheduleReader.splitConsecutive("123456789101112")).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        assertThat(TimetableScheduleReader.splitConsecutive("4567")).containsExactly(4, 5, 6, 7);
        assertThat(TimetableScheduleReader.splitConsecutive("10")).containsExactly(10);
        assertThat(TimetableScheduleReader.splitConsecutive("135")).isNull();
        assertThat(TimetableScheduleReader.splitConsecutive("20231234")).isNull();
    }

    @Test
    void 요일_시각_범위도_읽음() {
        TimetableScheduleReader.Result r = TimetableScheduleReader.read("월 09:00-10:15 공학관 101 3학점, 수 9:00~10:15");
        assertThat(r.times()).hasSize(2);
        assertThat(r.times().get(1)).containsExactly("WED", "09:00", "10:15");
        assertThat(r.room()).isEqualTo("공학관 101");
    }

    // 글 붙여넣기: 모델이 schedule에 글자 그대로 적은 결과 (사진과 같은 읽기)
    @Test
    void 글_붙여넣기_목록도_같은_읽기로_계산() throws Exception {
        List<Map<String, Object>> courses = new ArrayList<>();
        courses.add(course("컴퓨터네트워크", "하교수", 3, "schedule", "화123(이공관5층503호)"));
        courses.add(course("현장실습", "정바다", 12, "schedule", "수123456789101112"));
        courses.add(course("상법", "아교수", "3(3)", "schedule", "금(2-4) 법학관신관 201호"));
        courses.add(course("동양철학입문", "사교수", "3(3)", "schedule", "화(1) 교양관 210호 / 목(1) 교양관 210호"));
        Map<String, Object> timed = course("자료구조", "김교수", 3, "schedule", "월 09:00-10:15 공학관101");
        courses.add(timed);
        List<CourseDraftDto> r = parse(Map.of("courses", courses));
        assertPeriodCourse(r.get(0), "컴퓨터네트워크", "화 1-3", "이공관5층503호");
        assertPeriodCourse(r.get(1), "현장실습", "수 1-12", null);
        assertPeriodCourse(r.get(2), "상법", "금 2-4", "법학관신관 201호");
        assertPeriodCourse(r.get(3), "동양철학입문", "화 1, 목 1", "교양관 210호");
        assertThat(r.get(4).getTimes()).singleElement().satisfies(t -> assertThat(t.getDayOfWeek()).isEqualTo(1));
        assertThat(r.get(4).getRoom()).isEqualTo("공학관101");
    }

    @Test
    void 글_붙여넣기_개인정보_가리기는_요일_뒤_교시_숫자를_남김() {
        String text = "컴퓨터네트워크 3 하교수 화123(이공관5층503호)\n현장실습 12 정바다 수123456789101112\n학번 20231234567";
        String masked = PersonalInfoMasker.mask(text);
        assertThat(masked).contains("수123456789101112").contains("화123(이공관5층503호)").contains("학번 [숫자]");
        assertThat(PersonalInfoMasker.mask("월20231234")).isEqualTo("월[숫자]");      // 연속 교시가 아니면 가림
    }
}
