package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import web.mvc.domain.Member;
import web.mvc.support.TestMembers;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U4-1: 시간표 학기·과목 (나만 보기, 5분 단위, 겹침 경고, 탈퇴 시 삭제)
@SpringBootTest
@AutoConfigureMockMvc
class TimetableApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PasswordEncoder passwordEncoder;

    private final List<Long> members = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (Long no : members) {
            jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", no);
        }
        members.clear();
        testMembers.cleanUp();
    }

    private Member student() {
        Member m = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        members.add(m.getMemberNo());
        return m;
    }

    private ResultActions json(MockHttpServletRequestBuilder builder, Member member, Object body) throws Exception {
        return mockMvc.perform(builder.header("Authorization", testMembers.bearer(member))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private static Map<String, Object> time(int day, String start, String end) {
        return Map.of("dayOfWeek", day, "startTime", start, "endTime", end);
    }

    private static Map<String, Object> course(String name, Object... times) {
        Map<String, Object> c = new HashMap<>();
        c.put("name", name);
        c.put("times", List.of(times));
        return c;
    }

    private long id(ResultActions r) throws Exception {
        return objectMapper.readTree(r.andReturn().getResponse().getContentAsString()).get("courseId").asLong();
    }

    @Test
    void 과목을_넣으면_학기가_생기고_색상_학점_기본값() throws Exception {
        Member me = student();
        mockMvc.perform(get("/timetables/2027/SPRING").header("Authorization", testMembers.bearer(me)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.courses.length()").value(0));

        Map<String, Object> c = course("  자료구조 ", time(1, "09:00", "10:15"), time(3, "09:00", "10:15"));
        c.put("professor", "김교수");
        c.put("room", "");
        json(post("/timetables/2027/spring/courses"), me, c).andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("자료구조"))
                .andExpect(jsonPath("$.room").doesNotExist())
                .andExpect(jsonPath("$.credit").value(3.0))
                .andExpect(jsonPath("$.major").value(false))
                .andExpect(jsonPath("$.colorIndex").value(0))
                .andExpect(jsonPath("$.source").value("MANUAL"))
                .andExpect(jsonPath("$.times[1].dayOfWeek").value(3))
                .andExpect(jsonPath("$.times[0].startTime").value("09:00:00"))
                .andExpect(jsonPath("$.overlapWith.length()").value(0));
        json(post("/timetables/2027/SPRING/courses"), me, course("온라인 교양")).andExpect(status().isCreated())   // 시간 없는 과목
                .andExpect(jsonPath("$.colorIndex").value(1));

        mockMvc.perform(get("/timetables").header("Authorization", testMembers.bearer(me)))
                .andExpect(jsonPath("$.semesters[0].year").value(2027))
                .andExpect(jsonPath("$.semesters[0].term").value("SPRING"))
                .andExpect(jsonPath("$.semesters[0].courseCount").value(2))
                .andExpect(jsonPath("$.currentYear").isNumber())
                .andExpect(jsonPath("$.currentTerm").isString());
    }

    @Test
    void 시간이_겹쳐도_저장하고_겹치는_과목을_알려줌() throws Exception {
        Member me = student();
        long a = id(json(post("/timetables/2027/FALL/courses"), me, course("A", time(2, "10:00", "11:30"))).andExpect(status().isCreated()));
        long b = id(json(post("/timetables/2027/FALL/courses"), me, course("B", time(2, "11:00", "12:00")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.overlapWith[0]").value(a)));
        json(post("/timetables/2027/FALL/courses"), me, course("C", time(2, "11:30", "13:00")))   // A 끝 = C 시작, B와는 겹침
                .andExpect(jsonPath("$.overlapWith.length()").value(1)).andExpect(jsonPath("$.overlapWith[0]").value(b));

        JsonNode sem = objectMapper.readTree(mockMvc.perform(get("/timetables/2027/FALL").header("Authorization", testMembers.bearer(me)))
                .andReturn().getResponse().getContentAsString());
        assertThat(sem.get("courses")).hasSize(3);
        assertThat(sem.get("courses").get(1).get("overlapWith")).hasSize(2);     // B는 A·C와 겹침

        // 수정으로 겹침 해소: 시간대는 통째로 바뀜
        json(put("/timetables/courses/" + b), me, course("B", time(4, "11:00", "12:00"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.times.length()").value(1)).andExpect(jsonPath("$.times[0].dayOfWeek").value(4))
                .andExpect(jsonPath("$.overlapWith.length()").value(0));
    }

    @Test
    void 입력값_검사() throws Exception {
        Member me = student();
        Object[][] cases = {
                {course(""), "과목 이름을(를) 입력해 주세요."},
                {course("가".repeat(51)), "과목 이름은(는) 50자 이하로 입력해 주세요."},
                {course("X", time(0, "09:00", "10:00")), "요일을 골라 주세요."},
                {course("X", time(8, "09:00", "10:00")), "요일을 골라 주세요."},
                {course("X", time(1, "09:03", "10:00")), "시각은 5분 단위로 넣어 주세요."},
                {course("X", time(1, "10:00", "10:00")), "끝 시각은 시작 시각보다 늦어야 해요."},
                {course("X", time(1, "11:00", "10:00")), "끝 시각은 시작 시각보다 늦어야 해요."},
        };
        for (Object[] c : cases) {
            json(post("/timetables/2027/SPRING/courses"), me, c[0]).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value((String) c[1]));
        }
        Map<String, Object> credit = course("X");
        credit.put("credit", 2.3);
        json(post("/timetables/2027/SPRING/courses"), me, credit).andExpect(status().isBadRequest());
        credit.put("credit", 10.5);
        json(post("/timetables/2027/SPRING/courses"), me, credit).andExpect(status().isBadRequest());
        credit.put("credit", 1.5);
        json(post("/timetables/2027/SPRING/courses"), me, credit).andExpect(status().isCreated()).andExpect(jsonPath("$.credit").value(1.5));
        Map<String, Object> color = course("X");
        color.put("colorIndex", 10);
        json(post("/timetables/2027/SPRING/courses"), me, color).andExpect(status().isBadRequest());
        json(post("/timetables/2027/SPRING/courses"), me, course("X", time(1, "09:00", "10:00"), time(2, "09:00", "10:00"), time(3, "09:00", "10:00"),
                time(4, "09:00", "10:00"), time(5, "09:00", "10:00"), time(6, "09:00", "10:00"), time(7, "09:00", "10:00"), time(1, "11:00", "12:00")))
                .andExpect(status().isBadRequest());                                                     // 시간대 8개
        json(post("/timetables/2027/AUTUMN/courses"), me, course("X")).andExpect(status().isBadRequest());
        json(post("/timetables/1999/SPRING/courses"), me, course("X")).andExpect(status().isBadRequest());
    }

    @Test
    void 남의_과목은_404_학기_삭제() throws Exception {
        Member me = student();
        Member other = student();
        long mine = id(json(post("/timetables/2027/WINTER/courses"), me, course("계절학기")).andExpect(status().isCreated()));

        json(put("/timetables/courses/" + mine), other, course("남의 것")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/timetables/courses/" + mine).header("Authorization", testMembers.bearer(other))).andExpect(status().isNotFound());
        mockMvc.perform(get("/timetables/2027/WINTER").header("Authorization", testMembers.bearer(other)))
                .andExpect(jsonPath("$.courses.length()").value(0));

        mockMvc.perform(delete("/timetables/courses/" + mine).header("Authorization", testMembers.bearer(me))).andExpect(status().isNoContent());
        json(post("/timetables/2027/WINTER/courses"), me, course("다시")).andExpect(status().isCreated());
        mockMvc.perform(delete("/timetables/2027/WINTER").header("Authorization", testMembers.bearer(me))).andExpect(status().isNoContent());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_semester WHERE member_no = ?", Integer.class, me.getMemberNo())).isZero();
        mockMvc.perform(delete("/timetables/2027/WINTER").header("Authorization", testMembers.bearer(me))).andExpect(status().isNotFound());
        mockMvc.perform(get("/timetables")).andExpect(status().isUnauthorized());
    }

    @Test
    void 탈퇴하면_시간표_전부_삭제() throws Exception {
        Member me = student();
        json(post("/timetables/2027/SPRING/courses"), me, course("A", time(1, "09:00", "10:00"))).andExpect(status().isCreated());
        json(post("/timetables/2027/FALL/courses"), me, course("B", time(2, "09:00", "10:00"))).andExpect(status().isCreated());

        json(post("/members/my/withdraw"), me, Map.of("pwd", "abcd1234")).andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_semester WHERE member_no = ?", Integer.class, me.getMemberNo())).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_course c LEFT JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id WHERE s.timetable_semester_id IS NULL", Integer.class)).isZero();
    }
}
