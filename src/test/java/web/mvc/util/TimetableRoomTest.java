package web.mvc.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import web.mvc.dto.timetable.CourseDraftDto;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// 2026-12-10: 강의실이 여러 줄이면 공백으로 이어 붙이고, 30자를 넘으면 첫 줄만 (글 붙여넣기·사진·격자·목록형 공통)
class TimetableRoomTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String TWO_LINES = "남관 409호\n기본소성실(BLS)실습실";
    private static final String JOINED = "남관 409호 기본소성실(BLS)실습실";
    private static final String LONG = "남관 409호\n아주아주긴이름의기본소생술실습실과세미나실및강의실";

    private static CourseDraftDto first(Object root) throws Exception {
        return TimetableDraftParser.parse(MAPPER.writeValueAsString(root), 15).courses().get(0);
    }

    private static Map<String, Object> course(String room) {
        Map<String, Object> c = new HashMap<>();
        c.put("name", "IT영어이해");
        c.put("room", room);
        c.put("times", List.of(Map.of("day", "WED", "start", "09:55", "end", "12:35")));
        return c;
    }

    @Test
    void 글_붙여넣기_courses의_여러_줄_강의실은_공백으로() throws Exception {
        CourseDraftDto c = first(Map.of("courses", List.of(course(TWO_LINES))));
        assertThat(c.getRoom()).isEqualTo(JOINED);
        assertThat(c.getProblems()).isEmpty();
        assertThat(first(Map.of("courses", List.of(course("남관 409호\r\n\n  기본소성실(BLS)실습실  ")))).getRoom()).isEqualTo(JOINED);
    }

    @Test
    void 이어_붙여서_30자를_넘으면_첫_줄만() throws Exception {
        CourseDraftDto c = first(Map.of("courses", List.of(course(LONG))));
        assertThat(c.getRoom()).isEqualTo("남관 409호");
        assertThat(c.getProblems()).isEmpty();                                    // 잘랐다는 안내 없음 (첫 줄은 30자 안)
        assertThat(TimetableDraftParser.joinRoomLines("한 줄 강의실")).isEqualTo("한 줄 강의실");
        assertThat(TimetableDraftParser.joinRoomLines(" \n ")).isNull();
    }

    @Test
    void 사진_격자_객체_칸의_여러_줄_강의실도_같은_규칙() throws Exception {
        Map<String, Object> cell = new HashMap<>();
        cell.put("name", "IT영어이해");
        cell.put("professor", "라교수");
        cell.put("room", TWO_LINES);
        cell.put("col", "수");
        Map<String, Object> longCell = new HashMap<>(cell);
        longCell.put("name", "긴강의실과목");
        longCell.put("room", LONG);
        Map<String, Object> root = Map.of("header", List.of("시간", "월", "화", "수", "목", "금"),
                "rows", List.of(List.of("2\n09:55~10:45", "", "", cell, longCell, "")));
        List<CourseDraftDto> r = TimetableDraftParser.parse(MAPPER.writeValueAsString(root), 15).courses();
        assertThat(r.get(0).getRoom()).isEqualTo(JOINED);
        assertThat(r.get(1).getRoom()).isEqualTo("남관 409호");
    }

    @Test
    void 사진_목록형_강의실_열의_여러_줄도_같은_규칙() throws Exception {
        Map<String, Object> root = Map.of("header", List.of("교과목명", "담당교수", "학점", "강의시간", "강의실"),
                "rows", List.of(List.of("IT영어이해", "라교수", "3", "수(2-4)", TWO_LINES)));
        CourseDraftDto c = first(root);
        assertThat(c.getRoom()).isEqualTo(JOINED);
        assertThat(c.getPeriods()).isEqualTo("수 2-4");
    }

    @Test
    void 실제_원문의_두_줄_강의실() throws Exception {
        String raw = new String(TimetableRoomTest.class.getResourceAsStream("/timetable/shingu-grid-2-raw.json").readAllBytes(),
                java.nio.charset.StandardCharsets.UTF_8);
        List<CourseDraftDto> r = TimetableDraftParser.parse(raw, 15).courses();
        assertThat(r).filteredOn(c -> c.getName().equals("IT영어이해")).singleElement()
                .satisfies(c -> assertThat(c.getRoom()).isEqualTo(JOINED));
        assertThat(r).allSatisfy(c -> assertThat(c.getRoom()).doesNotContain("\n"));
    }
}
