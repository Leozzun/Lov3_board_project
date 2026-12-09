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
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U4-3: 학점 계산기 (성적 넣기, 만점 설정·바꾸기 막기, 재수강 안내, 나만 보기, 탈퇴)
@SpringBootTest
@AutoConfigureMockMvc
class GradeApiTest {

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
            jdbcTemplate.update("DELETE FROM grade_setting WHERE member_no = ?", no);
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

    private long course(Member m, int year, String term, String name, double credit, boolean major) throws Exception {
        Map<String, Object> c = new HashMap<>();
        c.put("name", name);
        c.put("credit", credit);
        c.put("major", major);
        return objectMapper.readTree(json(post("/timetables/" + year + "/" + term + "/courses"), m, c).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("courseId").asLong();
    }

    private ResultActions grade(Member m, long courseId, String grade, boolean exclude) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("grade", grade);
        body.put("excludeFromGpa", exclude);
        return json(put("/timetables/courses/" + courseId + "/grade"), m, body);
    }

    private JsonNode grades(Member m) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/grades").header("Authorization", testMembers.bearer(m)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void 성적을_넣으면_학기별_전체_평점과_취득_학점() throws Exception {
        Member me = student();
        JsonNode empty = grades(me);
        assertThat(empty.get("gradeScale").decimalValue()).isEqualByComparingTo("4.5");
        assertThat(empty.get("total").get("gpa").isNull()).isTrue();
        assertThat(empty.get("total").get("progressPercent").isNull()).isTrue();     // 졸업 목표 없음

        long a = course(me, 2026, "SPRING", "자료구조", 3, true);
        long b = course(me, 2026, "SPRING", "교양영어", 2, false);
        long c = course(me, 2026, "FALL", "운영체제", 3, true);
        long d = course(me, 2026, "FALL", "봉사", 1, false);
        course(me, 2027, "SPRING", "수강중", 3, false);
        grade(me, a, "A+", false).andExpect(status().isOk());
        grade(me, b, "b0", false).andExpect(status().isOk());                       // 소문자도 받음
        grade(me, c, "C+", false).andExpect(status().isOk());
        grade(me, d, "P", false).andExpect(status().isOk());

        JsonNode r = grades(me);
        // 전체: (4.5×3 + 3.0×2 + 2.5×3) / 8 = 27 / 8 = 3.375 → 3.38, 전공: (4.5×3 + 2.5×3) / 6 = 3.50
        assertThat(r.get("total").get("gpa").decimalValue()).isEqualByComparingTo("3.38");
        assertThat(r.get("total").get("majorGpa").decimalValue()).isEqualByComparingTo("3.50");
        assertThat(r.get("total").get("earnedCredits").decimalValue()).isEqualByComparingTo("9");
        assertThat(r.get("total").get("inProgressCredits").decimalValue()).isEqualByComparingTo("3");
        assertThat(r.get("semesters")).hasSize(3);
        assertThat(r.get("semesters").get(0).get("year").asInt()).isEqualTo(2027);           // 최근 학기부터
        assertThat(r.get("semesters").get(2).get("summary").get("gpa").decimalValue()).isEqualByComparingTo("3.90");   // 2026 1학기 (13.5+6)/5
        assertThat(r.get("letters").toString()).isEqualTo("[\"A+\",\"A0\",\"B+\",\"B0\",\"C+\",\"C0\",\"D+\",\"D0\",\"F\",\"P\",\"NP\"]");

        // 성적 지우기 = 수강 중
        // 성적 지우기 = 수강 중: (4.5×3 + 3.0×2) / 5 = 3.90, 수강 중 학점 3 + 3
        grade(me, c, null, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.total.gpa").value(3.9))
                .andExpect(jsonPath("$.total.inProgressCredits").value(6));
    }

    @Test
    void 만점표에_없는_글자는_400_남의_과목은_404() throws Exception {
        Member me = student();
        Member other = student();
        long a = course(me, 2026, "SPRING", "A", 3, false);
        grade(me, a, "A-", false).andExpect(status().isBadRequest());                         // 4.5에는 A- 없음
        grade(me, a, "Z", false).andExpect(status().isBadRequest());
        grade(other, a, "A+", false).andExpect(status().isNotFound());
        mockMvc.perform(get("/grades")).andExpect(status().isUnauthorized());
    }

    @Test
    void 만점_설정과_43에만_있는_글자가_남으면_45로_못_바꿈() throws Exception {
        Member me = student();
        long a = course(me, 2026, "SPRING", "자료구조", 3, false);
        json(put("/grades/settings"), me, Map.of("gradeScale", 4.0)).andExpect(status().isBadRequest());
        json(put("/grades/settings"), me, Map.of("gradeScale", 4.5, "graduationCredit", 0)).andExpect(status().isBadRequest());
        json(put("/grades/settings"), me, Map.of("gradeScale", 4.5, "graduationCredit", 301)).andExpect(status().isBadRequest());

        json(put("/grades/settings"), me, Map.of("gradeScale", 4.3, "graduationCredit", 130)).andExpect(status().isOk())
                .andExpect(jsonPath("$.gradeScale").value(4.3)).andExpect(jsonPath("$.graduationCredit").value(130))
                .andExpect(jsonPath("$.letters[2]").value("A-"));
        grade(me, a, "A-", false).andExpect(status().isOk())
                .andExpect(jsonPath("$.total.gpa").value(3.7))
                .andExpect(jsonPath("$.total.progressPercent").value(2));                       // 3 / 130 → 2% (내림)

        json(put("/grades/settings"), me, Map.of("gradeScale", 4.5)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(startsWith("4.5 만점표에 없는 성적이 있어요. 먼저 고쳐 주세요: 자료구조(2026 1학기 A-)")));
        grade(me, a, "A0", false).andExpect(status().isOk());
        json(put("/grades/settings"), me, Map.of("gradeScale", 4.5)).andExpect(status().isOk())
                .andExpect(jsonPath("$.total.gpa").value(4.0))
                .andExpect(jsonPath("$.total.progressPercent").doesNotExist());                // 목표를 안 보내면 비움
    }

    @Test
    void 이전_학기_같은_이름_과목은_재수강_안내만_하고_빼기는_직접() throws Exception {
        Member me = student();
        long old = course(me, 2026, "SPRING", "자료구조", 3, true);
        long retake = course(me, 2027, "SPRING", " 자료구조 ", 3, true);
        grade(me, old, "C+", false);
        grade(me, retake, "A0", false);

        JsonNode r = grades(me);
        JsonNode newer = r.get("semesters").get(0).get("courses").get(0);
        assertThat(newer.get("earlierSameName")).hasSize(1);
        assertThat(newer.get("earlierSameName").get(0).get("courseId").asLong()).isEqualTo(old);
        assertThat(newer.get("earlierSameName").get(0).get("grade").asText()).isEqualTo("C+");
        assertThat(r.get("semesters").get(1).get("courses").get(0).get("earlierSameName")).isEmpty();    // 이전 과목 쪽엔 안내 없음
        assertThat(r.get("total").get("gpa").decimalValue()).isEqualByComparingTo("3.25");               // 자동으로 빼지 않음

        grade(me, old, "C+", true).andExpect(jsonPath("$.total.gpa").value(4.0))
                .andExpect(jsonPath("$.total.earnedCredits").value(3))
                .andExpect(jsonPath("$.semesters[0].courses[0].earlierSameName.length()").value(0));
    }

    @Test
    void 성적은_시간표_응답과_공개_프로필에_안_나오고_탈퇴하면_설정_삭제() throws Exception {
        Member me = student();
        long a = course(me, 2026, "SPRING", "자료구조", 3, false);
        grade(me, a, "A+", false);
        json(put("/grades/settings"), me, Map.of("gradeScale", 4.5, "graduationCredit", 130)).andExpect(status().isOk());

        String timetable = mockMvc.perform(get("/timetables/2026/SPRING").header("Authorization", testMembers.bearer(me)))
                .andReturn().getResponse().getContentAsString();
        assertThat(timetable).doesNotContain("grade", "A+", "excludeFromGpa");

        json(post("/members/my/withdraw"), me, Map.of("pwd", "abcd1234")).andExpect(status().isNoContent());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM grade_setting WHERE member_no = ?", Integer.class, me.getMemberNo())).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_semester WHERE member_no = ?", Integer.class, me.getMemberNo())).isZero();
    }
}
