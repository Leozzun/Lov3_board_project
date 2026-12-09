package web.mvc.util;

import org.junit.jupiter.api.Test;
import web.mvc.dto.timetable.CourseDraftDto;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// U4-4: AI 출력 → 과목 초안 (이상한 값 거르기)
class TimetableDraftParserTest {

    @Test
    void 정상_JSON과_코드블록() {
        String json = "{\"courses\":[{\"name\":\"자료구조\",\"professor\":\"김교수\",\"room\":\"공학관 101\",\"credit\":3,"
                + "\"times\":[{\"day\":\"MON\",\"start\":\"09:00\",\"end\":\"10:15\"},{\"day\":\"wed\",\"start\":\"9:00\",\"end\":\"10:15\"}],\"periods\":null}]}";
        for (String text : new String[]{json, "```json\n" + json + "\n```"}) {
            TimetableDraftParser.Result r = TimetableDraftParser.parse(text);
            CourseDraftDto c = r.courses().get(0);
            assertThat(c.getName()).isEqualTo("자료구조");
            assertThat(c.getCredit()).isEqualByComparingTo("3.0");
            assertThat(c.getTimes()).hasSize(2);
            assertThat(c.getTimes().get(1).getDayOfWeek()).isEqualTo(3);
            assertThat(c.getTimes().get(1).getStartTime()).isEqualTo(LocalTime.of(9, 0));
            assertThat(c.getProblems()).isEmpty();
        }
    }

    @Test
    void JSON이_아니면_형식_오류() {
        assertThatThrownBy(() -> TimetableDraftParser.parse("과목을 찾았어요: 자료구조")).isInstanceOf(TimetableDraftParser.FormatException.class);
        assertThatThrownBy(() -> TimetableDraftParser.parse("{\"items\":[]}")).isInstanceOf(TimetableDraftParser.FormatException.class);
        assertThatThrownBy(() -> TimetableDraftParser.parse(null)).isInstanceOf(TimetableDraftParser.FormatException.class);
    }

    @Test
    void 이상한_값은_거르고_알린다() {
        String json = "{\"courses\":["
                + "{\"name\":\"\",\"times\":[]},"                                                            // 이름 없음 → 버림
                + "{\"name\":\"운영체제\",\"credit\":2.3,\"times\":["
                + "{\"day\":\"MOON\",\"start\":\"09:00\",\"end\":\"10:00\"},"                                  // 요일 이상
                + "{\"day\":\"TUE\",\"start\":\"11:00\",\"end\":\"10:00\"},"                                   // 시작 ≥ 끝
                + "{\"day\":\"THU\",\"start\":\"25:00\",\"end\":\"26:00\"},"                                   // 시각 이상
                + "{\"day\":\"FRI\",\"start\":\"13:02\",\"end\":\"14:13\"}]},"                                 // 5분 맞추기
                + "{\"name\":\"컴퓨터구조\",\"times\":[],\"periods\":\"월 1-2, 수 3\"},"                       // 교시만
                + "{\"name\":\"" + "가".repeat(60) + "\",\"professor\":\"" + "나".repeat(40) + "\",\"times\":[]}]}";
        TimetableDraftParser.Result r = TimetableDraftParser.parse(json);
        assertThat(r.courses()).hasSize(3);

        CourseDraftDto os = r.courses().get(0);
        assertThat(os.getCredit()).isNull();
        assertThat(os.getTimes()).hasSize(1);
        assertThat(os.getTimes().get(0).getStartTime()).isEqualTo(LocalTime.of(13, 0));
        assertThat(os.getTimes().get(0).getEndTime()).isEqualTo(LocalTime.of(14, 15));
        assertThat(os.getProblems()).contains("학점을 읽지 못했어요.", "읽지 못한 시간이 있어요. 요일과 시간을 확인해 주세요.", "시간을 5분 단위로 맞췄어요.");

        CourseDraftDto period = r.courses().get(1);
        assertThat(period.getTimes()).isEmpty();
        assertThat(period.getPeriods()).isEqualTo("월 1-2, 수 3");
        assertThat(period.getProblems()).containsExactly("교시만 있어서 시간을 못 넣었어요. '교시 → 시각'으로 채워 주세요.");

        CourseDraftDto longOne = r.courses().get(2);
        assertThat(longOne.getName()).hasSize(50);
        assertThat(longOne.getProfessor()).hasSize(30);
        assertThat(longOne.getProblems()).contains("과목 이름이 길어서 50자로 잘랐어요.");
    }

    @Test
    void 과목은_30개까지() {
        StringBuilder sb = new StringBuilder("{\"courses\":[");
        for (int i = 0; i < 32; i++) sb.append(i == 0 ? "" : ",").append("{\"name\":\"과목").append(i).append("\",\"times\":[]}");
        TimetableDraftParser.Result r = TimetableDraftParser.parse(sb.append("]}").toString());
        assertThat(r.courses()).hasSize(30);
        assertThat(r.notices()).containsExactly("과목은 30개까지만 가져왔어요. (2개 제외)");
    }
}
