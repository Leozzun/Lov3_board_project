package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import web.mvc.domain.Member;
import web.mvc.repository.MemberRepository;
import web.mvc.support.TestMembers;
import web.mvc.util.DepartmentKey;
import web.mvc.util.SemesterCalendar;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

// U4-6 6단계: 관리자 지표의 우리 과 시간표·과목 목록 숫자. 보이는 묶음·과목 수, 넣은 방법 비율, 쓰지 않기 회원 수. 학교·학과별 세부 없음
@SpringBootTest
@AutoConfigureMockMvc
class AdminStatsTimetableTest {

    private static final String DEPT = "지표시간표시험과";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MemberRepository memberRepository;

    private final List<Long> members = new ArrayList<>();
    private SemesterCalendar.YearTerm now;
    private Member admin;
    private Long schoolId;

    @BeforeEach
    void setUp() {
        now = SemesterCalendar.currentOf(LocalDate.now(ZoneId.of("Asia/Seoul")));
        admin = testMembers.create("ROLE_ADMIN");
        schoolId = jdbcTemplate.queryForObject("SELECT school_id FROM member WHERE member_no = ?", Long.class, student().getMemberNo());
    }

    @AfterEach
    void cleanUp() {
        for (Long no : members) jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", no);
        jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no IS NULL AND share_department_key = ?", DepartmentKey.of(DEPT));
        jdbcTemplate.update("DELETE FROM timetable_catalog_hidden WHERE summary LIKE '%지표시험%'");
        members.clear();
        testMembers.cleanUp();
    }

    private Member student() {
        Member m = testMembers.create("ROLE_USER");
        m.setDepartment(DEPT);
        members.add(m.getMemberNo());
        return memberRepository.save(m);
    }

    private JsonNode call(MockHttpServletRequestBuilder b, Member m, Object body) throws Exception {
        b.header("Authorization", testMembers.bearer(m));
        if (body != null) b.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        String text = mockMvc.perform(b).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return text.isEmpty() ? null : objectMapper.readTree(text);
    }

    private static Map<String, Object> course(String name, int day) {
        return Map.of("name", name, "times", List.of(Map.of("dayOfWeek", day, "startTime", "09:00", "endTime", "10:00")));
    }

    private void owner(String source, List<Map<String, Object>> courses, boolean seen) throws Exception {
        Member m = student();
        call(post("/timetables/" + now.year() + "/" + now.term() + "/courses/batch"), m, Map.of("source", source, "courses", courses));
        if (seen) call(post("/timetables/catalog/notice"), m, null);
    }

    private JsonNode timetable(Long school) throws Exception {
        return call(get("/admin/stats" + (school == null ? "" : "?schoolId=" + school)), admin, null).get("timetable");
    }

    private static int source(JsonNode t, String s) {
        for (JsonNode n : t.get("sources")) if (s.equals(n.get("source").asText())) return n.get("courses").asInt();
        throw new AssertionError(s);
    }

    @Test
    void 보이는_묶음_과목_수와_넣은_방법과_쓰지_않기를_센다() throws Exception {
        JsonNode before = timetable(schoolId);
        JsonNode beforeAll = timetable(null);
        List<Map<String, Object>> three = List.of(course("지표시험 가", 1), course("지표시험 나", 2), course("지표시험 다", 3));
        owner("MANUAL", three, true);
        owner("AI_TEXT", three, true);
        owner("AI_IMAGE", List.of(course("지표시험 혼자", 4)), true);                     // 1명이라 안 보임
        owner("CATALOG", List.of(course("지표시험 가", 1)), false);                       // 안내 전이라 안 셈 (넣은 방법에는 셈)
        Member off = student();
        call(put("/timetables/catalog/setting"), off, Map.of("excluded", true));
        // 관리자 등록 과목 1개 → 바로 보임
        call(post("/admin/timetables"), admin, Map.of("schoolId", schoolId, "year", now.year(), "term", now.term(), "department", DEPT, "courses", List.of(course("지표시험 관리자", 5))));

        JsonNode after = timetable(schoolId);
        assertThat(after.get("year").asInt()).isEqualTo(now.year());
        assertThat(after.get("term").asText()).isEqualTo(now.term());
        assertThat(after.get("visibleBundles").asInt() - before.get("visibleBundles").asInt()).isEqualTo(1);
        assertThat(after.get("visibleCourses").asInt() - before.get("visibleCourses").asInt()).isEqualTo(4);   // 가·나·다 + 관리자
        assertThat(source(after, "MANUAL") - source(before, "MANUAL")).isEqualTo(3);
        assertThat(source(after, "AI_TEXT") - source(before, "AI_TEXT")).isEqualTo(3);
        assertThat(source(after, "AI_IMAGE") - source(before, "AI_IMAGE")).isEqualTo(1);
        assertThat(source(after, "CATALOG") - source(before, "CATALOG")).isEqualTo(1);       // 관리자 과목은 회원 과목이 아니라 안 셈
        assertThat(after.get("excluded").asInt() - before.get("excluded").asInt()).isEqualTo(1);
        assertThat(after.get("sources").findValuesAsText("source")).containsExactly("MANUAL", "AI_TEXT", "AI_IMAGE", "CATALOG");
        assertThat(timetable(null).get("visibleCourses").asInt() - beforeAll.get("visibleCourses").asInt()).isEqualTo(4);

        // 숨기면 바로 빠짐
        JsonNode view = call(get("/admin/timetables").param("schoolId", String.valueOf(schoolId)).param("year", String.valueOf(now.year()))
                .param("term", now.term()).param("department", DEPT), admin, null);
        String key = null;
        for (JsonNode c : view.get("courses")) if ("지표시험 가".equals(c.get("name").asText())) key = c.get("key").asText();
        call(post("/admin/timetables/hidden"), admin, Map.of("schoolId", schoolId, "year", now.year(), "term", now.term(), "kind", "COURSE", "key", key));
        JsonNode hidden = timetable(schoolId);
        assertThat(hidden.get("visibleCourses").asInt() - before.get("visibleCourses").asInt()).isEqualTo(3);
        assertThat(hidden.get("visibleBundles").asInt() - before.get("visibleBundles").asInt()).isZero();   // 숨긴 과목이 든 묶음도 빠짐

        // 학교·학과 단위 세부나 회원 정보는 없음
        List<String> fields = new ArrayList<>();
        after.fieldNames().forEachRemaining(fields::add);
        assertThat(fields).containsExactlyInAnyOrder("year", "term", "visibleBundles", "visibleCourses", "sources", "excluded");
        assertThat(after.toString()).doesNotContain(DEPT, "member");
    }
}
