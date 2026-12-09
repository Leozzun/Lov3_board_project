package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.dto.timetable.CourseDraftDto;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

// U4-5 (2026-12-09): 목록형 시간표(고려대 희망과목 내역)를 모델이 어떤 모양으로 보내도 요일·교시를 살림
class TimetableListFormatTest {

    private static final String PERIOD_PROBLEM = "교시만 있어서 시간을 못 넣었어요. '교시 → 시각'으로 채워 주세요.";

    private static CourseDraftDto one(String courseJson) {
        TimetableDraftParser.Result r = TimetableDraftParser.parse("{\"header\":[],\"rows\":[],\"courses\":[" + courseJson + "]}", 15);
        assertThat(r.courses()).hasSize(1);
        return r.courses().get(0);
    }

    // 교시만 있는 과목은 미리보기의 "교시 → 시각" 안내가 뜨는 조건(periods 있음 + 문제 문구)
    private static void assertPeriods(CourseDraftDto c, String periods) {
        assertThat(c.getPeriods()).isEqualTo(periods);
        assertThat(c.getTimes()).isEmpty();
        assertThat(c.getProblems()).contains(PERIOD_PROBLEM);
    }

    @Test
    void times의_day가_한글_요일_영어_대소문자_모두_받음() {
        for (String day : new String[]{"화", "화요일", "TUE", "Tue", "tuesday"}) {
            CourseDraftDto c = one("{\"name\":\"자료구조\",\"times\":[{\"day\":\"" + day + "\",\"start\":\"09:00\",\"end\":\"10:15\"}]}");
            assertThat(c.getTimes()).singleElement().satisfies(t -> {
                assertThat(t.getDayOfWeek()).isEqualTo(2);
                assertThat(t.getStartTime()).isEqualTo(LocalTime.of(9, 0));
            });
            assertThat(c.getProblems()).isEmpty();
        }
    }

    @Test
    void periods가_문자열_배열_괄호_형식_모두_받음() {
        assertPeriods(one("{\"name\":\"동양철학입문\",\"times\":[],\"periods\":\"화 1, 목 1\"}"), "화 1, 목 1");
        assertPeriods(one("{\"name\":\"동양철학입문\",\"times\":[],\"periods\":[\"화 1\",\"목 1\"]}"), "화 1, 목 1");
        assertPeriods(one("{\"name\":\"동양철학입문\",\"times\":[],\"periods\":\"화(1) / 목(1)\"}"), "화 1, 목 1");
        CourseDraftDto withRoom = one("{\"name\":\"동양철학입문\",\"room\":null,\"times\":[],\"periods\":[\"화(1) 교양관 210호\",\"목(1) 교양관 210호\"]}");
        assertPeriods(withRoom, "화 1, 목 1");
        assertThat(withRoom.getRoom()).isEqualTo("교양관 210호");
    }

    @Test
    void 시간_교시가_비었는데_강의실에_묶음이_있으면_뽑고_강의실만_남김() {
        CourseDraftDto c = one("{\"name\":\"동양철학입문\",\"room\":\"화(1) 교양관 210호 / 목(1) 교양관 210호\",\"times\":[],\"periods\":null}");
        assertPeriods(c, "화 1, 목 1");
        assertThat(c.getRoom()).isEqualTo("교양관 210호");

        CourseDraftDto law = one("{\"name\":\"상법\",\"room\":\"금(2-4) 법학관신관 201호\",\"times\":[],\"periods\":null}");
        assertPeriods(law, "금 2-4");
        assertThat(law.getRoom()).isEqualTo("법학관신관 201호");
    }

    @Test
    void 시간_교시가_비었는데_다른_값에_묶음이_있으면_뽑음() {
        CourseDraftDto c = one("{\"name\":\"Topic Course\",\"room\":null,\"lectureTime\":\"목(7-9) 현차관 B202호\",\"times\":[]}");
        assertPeriods(c, "목 7-9");
        assertThat(c.getRoom()).isEqualTo("현차관 B202호");

        CourseDraftDto inProfessor = one("{\"name\":\"상법\",\"professor\":\"금(2-4) 법학관신관 201호\",\"times\":[]}");
        assertPeriods(inProfessor, "금 2-4");
        assertThat(inProfessor.getProfessor()).isNull();
    }

    @Test
    void times에_시각_없이_periods가_들어온_이상한_모양() {
        CourseDraftDto c = one("{\"name\":\"상법\",\"professor\":\"아교수\",\"room\":\"법학관신관 201호\",\"credit\":\"3(3)\","
                + "\"times\":[{\"day\":\"금\",\"start\":null,\"end\":null,\"periods\":\"2-4\"}],\"periods\":null}");
        assertPeriods(c, "금 2-4");
        assertThat(c.getCredit()).isEqualByComparingTo("3");
        assertThat(c.getProblems()).doesNotContain("읽지 못한 시간이 있어요. 요일과 시간을 확인해 주세요.");

        CourseDraftDto two = one("{\"name\":\"동양철학입문\",\"times\":[{\"day\":\"화요일\",\"start\":null,\"end\":null,\"periods\":\"(1)\"},"
                + "{\"day\":\"Thu\",\"start\":null,\"end\":null,\"period\":\"1교시\"}]}");
        assertPeriods(two, "화 1, 목 1");

        CourseDraftDto dayOnly = one("{\"name\":\"상법\",\"times\":[{\"day\":\"금(2-4)\",\"start\":null,\"end\":null}]}");
        assertPeriods(dayOnly, "금 2-4");
    }

    @Test
    void 요일만_있고_시각_교시가_없으면_읽지_못한_시간으로() {
        CourseDraftDto c = one("{\"name\":\"상법\",\"times\":[{\"day\":\"금\",\"start\":null,\"end\":null}]}");
        assertThat(c.getTimes()).isEmpty();
        assertThat(c.getProblems()).contains("읽지 못한 시간이 있어요. 요일과 시간을 확인해 주세요.");
    }

    @Test
    void 일곱_과목_목록형_courses가_모두_교시를_가짐() {
        String json = "{\"header\":[],\"rows\":[],\"courses\":["
                + "{\"name\":\"상법\",\"room\":\"금(2-4) 법학관신관 201호\",\"times\":[]},"
                + "{\"name\":\"동양철학입문\",\"times\":[],\"periods\":[\"화(1)\",\"목(1)\"]},"
                + "{\"name\":\"Topic Course\",\"times\":[{\"day\":\"목\",\"start\":null,\"end\":null,\"periods\":\"7-9\"}]}]}";
        TimetableDraftParser.Result r = TimetableDraftParser.parse(json, 15);
        assertThat(r.courses()).extracting(CourseDraftDto::getPeriods).containsExactly("금 2-4", "화 1, 목 1", "목 7-9");
        assertThat(r.courses()).allSatisfy(c -> assertThat(c.getProblems()).contains(PERIOD_PROBLEM));
    }
}
