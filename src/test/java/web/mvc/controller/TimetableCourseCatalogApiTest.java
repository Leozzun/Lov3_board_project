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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import web.mvc.domain.Member;
import web.mvc.repository.MemberRepository;
import web.mvc.support.TestMembers;
import web.mvc.util.DepartmentKey;
import web.mvc.util.SemesterCalendar;
import web.mvc.util.TimetableShareHash;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

// U4-6: 우리 과 과목 목록·과목 이름 자동완성 API (응답 필드 고정, 정렬, 2글자·20개, 범위). 세는 규칙은 TimetableCatalogRuleTest
@SpringBootTest
@AutoConfigureMockMvc
class TimetableCourseCatalogApiTest {

    private static final String DEPT = "과목목록시험과";
    private static final String OTHER_DEPT = "과목목록다른과";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MemberRepository memberRepository;

    private final List<Long> members = new ArrayList<>();
    private SemesterCalendar.YearTerm now;

    @BeforeEach
    void setUp() {
        now = SemesterCalendar.currentOf(LocalDate.now(ZoneId.of("Asia/Seoul")));
    }

    @AfterEach
    void cleanUp() {
        for (Long no : members) jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", no);
        jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no IS NULL AND share_department_key = ?", DepartmentKey.of(DEPT));
        members.clear();
        testMembers.cleanUp();
    }

    // ── 도우미 ──

    private Member student(String department) {
        Member m = testMembers.create("ROLE_USER");
        m.setDepartment(department);
        members.add(m.getMemberNo());
        return memberRepository.save(m);
    }

    private record Res(int status, JsonNode body) {
    }

    private Res call(MockHttpServletRequestBuilder b, Member m, Object body) throws Exception {
        b.header("Authorization", testMembers.bearer(m));
        if (body != null) b.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        MvcResult r = mockMvc.perform(b).andReturn();
        String text = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return new Res(r.getResponse().getStatus(), text.isEmpty() ? null : objectMapper.readTree(text));
    }

    private String path() {
        return "/timetables/" + now.year() + "/" + now.term();
    }

    private static Map<String, Object> course(String name, int day, String start, String end) {
        Map<String, Object> c = new HashMap<>();
        c.put("name", name);
        c.put("times", List.of(Map.of("dayOfWeek", day, "startTime", start, "endTime", end)));
        return c;
    }

    private static Map<String, Object> course(String name, int day) {
        return course(name, day, "09:00", "10:00");
    }

    private static Map<String, Object> with(Map<String, Object> c, String professor, String room, Object credit) {
        c.put("professor", professor);
        c.put("room", room);
        c.put("credit", credit);
        return c;
    }

    private void owner(String department, List<Map<String, Object>> courses) throws Exception {
        Member m = student(department);
        assertThat(call(post(path() + "/courses/batch"), m, Map.of("courses", courses)).status()).isEqualTo(201);
        assertThat(call(post("/timetables/catalog/notice"), m, null).status()).isEqualTo(200);
    }

    private void two(String department, List<Map<String, Object>> courses) throws Exception {
        owner(department, courses);
        owner(department, courses);
    }

    private Res list(Member m) throws Exception {
        return call(get(path() + "/catalog/courses"), m, null);
    }

    private Res search(Member m, String name) throws Exception {
        return call(get(path() + "/catalog/courses/search").param("name", name), m, null);
    }

    private static List<String> names(Res r) {
        assertThat(r.status()).isEqualTo(200);
        return r.body().get("courses").findValuesAsText("name");
    }

    private static List<String> fields(JsonNode n) {
        List<String> f = new ArrayList<>();
        n.fieldNames().forEachRemaining(f::add);
        return f;
    }

    // 관리자 등록 과목 (등록 API는 5단계라 DB에 직접)
    private void admin(String name, int day, String professor) {
        Long school = jdbcTemplate.queryForObject("SELECT school_id FROM member WHERE member_no = ?", Long.class, members.get(0));
        List<Long> ids = jdbcTemplate.queryForList("SELECT timetable_semester_id FROM timetable_semester WHERE member_no IS NULL AND share_department = ?", Long.class, DEPT);
        if (ids.isEmpty()) {
            jdbcTemplate.update("INSERT INTO timetable_semester (member_no, year, term, reg_date, share_school_id, share_department, share_department_key, share_key_version, share_title) VALUES (NULL, ?, ?, NOW(6), ?, ?, ?, ?, '과목 목록')",
                    now.year(), now.term(), school, DEPT, DepartmentKey.of(DEPT), TimetableShareHash.VERSION);
            ids = jdbcTemplate.queryForList("SELECT timetable_semester_id FROM timetable_semester WHERE member_no IS NULL AND share_department = ?", Long.class, DEPT);
        }
        String key = TimetableShareHash.courseKey(new TimetableShareHash.Course(name, List.of(new TimetableShareHash.Slot(day, LocalTime.of(9, 0), LocalTime.of(10, 0)))));
        jdbcTemplate.update("INSERT INTO timetable_course (timetable_semester_id, name, name_key, course_key, professor, credit, reg_date, mod_date) VALUES (?, ?, ?, ?, ?, 2.0, NOW(6), NOW(6))",
                ids.get(0), name, TimetableShareHash.nameKey(name), key, professor);
        jdbcTemplate.update("INSERT INTO timetable_course_time (timetable_course_id, day_of_week, start_time, end_time) SELECT MAX(timetable_course_id), ?, '09:00', '10:00' FROM timetable_course WHERE course_key = ? AND timetable_semester_id = ?", day, key, ids.get(0));
    }

    // ── 응답 ──

    @Test
    void 응답_필드는_고정이고_회원_학기_시각_인원수가_없음() throws Exception {
        Member me = student(DEPT);
        two(DEPT, List.of(with(course("목록 자료구조", 1), "김교수", "101", 2.5)));
        for (Res r : List.of(list(me), search(me, "목록"))) {
            assertThat(fields(r.body())).containsExactlyInAnyOrder("department", "courses");
            assertThat(r.body().get("department").asText()).isEqualTo(DEPT);
            JsonNode c = r.body().get("courses").get(0);
            assertThat(fields(c)).containsExactlyInAnyOrder("key", "official", "name", "professor", "room", "credit", "times");
            assertThat(fields(c.get("times").get(0))).containsExactlyInAnyOrder("dayOfWeek", "startTime", "endTime");
            assertThat(c.get("official").asBoolean()).isFalse();
            assertThat(c.get("professor").asText()).isEqualTo("김교수");
            assertThat(c.get("room").asText()).isEqualTo("101");
            assertThat(c.get("credit").decimalValue()).isEqualByComparingTo("2.5");
            assertThat(c.get("times").toString()).isEqualTo("[{\"dayOfWeek\":1,\"startTime\":\"09:00:00\",\"endTime\":\"10:00:00\"}]");
            assertThat(r.body().toString()).doesNotContainIgnoringCase("member", "semester", "date", "count", "users", "major", "grade", "courseId");
        }
    }

    @Test
    void 교수_강의실_학점은_보이는_범위에서_2명이_같을_때만() throws Exception {
        Member me = student(DEPT);
        owner(DEPT, List.of(with(course("목록자료구조", 1), "김교수", "101", 2.0)));
        owner(DEPT, List.of(with(course("목록 자료구조", 1), "박교수", "102", 3.0)));
        owner(OTHER_DEPT, List.of(with(course("목록자료구조", 1), "김 교수", "101", 2.0)));
        JsonNode mine = list(me).body().get("courses").get(0);
        for (String f : List.of("professor", "room", "credit")) assertThat(mine.get(f).isNull()).as(f).isTrue();     // 우리 과에서는 1명씩
        JsonNode school = search(me, "목록자료").body().get("courses").get(0);
        assertThat(school.get("professor").asText()).isIn("김교수", "김 교수");
        assertThat(school.get("room").asText()).isEqualTo("101");
        assertThat(school.get("credit").decimalValue()).isEqualByComparingTo("2");
        assertThat(school.get("name").asText()).isEqualTo("목록자료구조");                        // 많이 쓴 표기
    }

    @Test
    void 한_사람이_같은_과목을_두_번_넣어도_한_명() throws Exception {
        Member me = student(DEPT);
        Map<String, Object> c = with(course("목록중복", 1), "김교수", "101", 2.0);
        owner(DEPT, List.of(c, c));
        assertThat(names(list(me))).isEmpty();
        assertThat(names(search(me, "목록중복"))).isEmpty();
        owner(DEPT, List.of(with(course("목록중복", 1), "박교수", null, 2.0)));
        JsonNode r = list(me).body().get("courses").get(0);
        assertThat(r.get("professor").isNull()).isTrue();
        assertThat(r.get("credit").decimalValue()).isEqualByComparingTo("2");                  // 두 줄 학점을 더하지 않음
    }

    // ── 정렬·개수 ──

    @Test
    void 관리자_등록분_먼저_그다음_이름_시간순이고_많이_듣는_순서가_아님() throws Exception {
        Member me = student(DEPT);
        two(DEPT, List.of(course("목록다", 1), course("목록나", 3), course("목록나", 1, "13:00", "14:00"), course("목록나", 1)));
        owner(DEPT, List.of(course("목록다", 1)));
        admin("목록하", 5, "학과교수");
        for (Res r : List.of(list(me), search(me, "목록"))) {
            assertThat(names(r)).containsExactly("목록하", "목록나", "목록나", "목록나", "목록다");
            JsonNode c = r.body().get("courses");
            assertThat(c.get(0).get("official").asBoolean()).isTrue();
            assertThat(c.get(0).get("professor").asText()).isEqualTo("학과교수");
            assertThat(c.get(1).get("times").get(0).get("startTime").asText()).startsWith("09:00");
            assertThat(c.get(2).get("times").get(0).get("startTime").asText()).startsWith("13:00");
            assertThat(c.get(3).get("times").get(0).get("dayOfWeek").asInt()).isEqualTo(3);
        }
    }

    @Test
    void 자동완성은_20개까지이고_관리자_등록분은_안_잘림() throws Exception {
        Member me = student(DEPT);
        List<Map<String, Object>> many = new ArrayList<>();
        for (int i = 0; i < 25; i++) many.add(course(String.format("목록과목%02d", i), 1));
        two(DEPT, many);
        admin("목록하", 5, null);
        List<String> found = names(search(me, "목록"));
        assertThat(found).hasSize(20).startsWith("목록하", "목록과목00").endsWith("목록과목18");
        assertThat(names(list(me))).hasSize(26);
    }

    @Test
    void 자동완성은_공백을_뺀_2글자부터이고_대소문자_띄어쓰기를_무시하고_특수문자는_글자_그대로() throws Exception {
        Member me = student(DEPT);
        two(DEPT, List.of(course("목록 C++ Data_A", 1), course("목록100%실습", 2), course("목록dataXa", 3)));
        for (String q : List.of("", "목", " 목 ", "ａ", "없는과목이름")) assertThat(names(search(me, q))).as("[%s]", q).isEmpty();
        assertThat(names(search(me, "록 c"))).containsExactly("목록 C++ Data_A");                 // 가운데 글자도
        assertThat(names(search(me, "ＤＡＴＡ_ａ"))).containsExactly("목록 C++ Data_A");            // 전각, _ 는 아무 글자가 아님
        assertThat(names(search(me, "0%실"))).containsExactly("목록100%실습");
        assertThat(names(search(me, "%%"))).isEmpty();
        assertThat(names(search(me, "!_"))).isEmpty();
        assertThat(names(search(me, "목록".repeat(100)))).isEmpty();
        assertThat(call(get(path() + "/catalog/courses/search"), me, null).status()).isEqualTo(400);
    }

    // ── 넣은 방법 (source) ──

    @Test
    void 목록에서_고른_과목은_CATALOG_안_보내면_MANUAL_수정해도_그대로() throws Exception {
        Member me = student(DEPT);
        Map<String, Object> picked = course("목록넣기", 1);
        picked.put("source", "CATALOG");
        Res added = call(post(path() + "/courses"), me, picked);
        assertThat(added.status()).isEqualTo(201);
        assertThat(added.body().get("source").asText()).isEqualTo("CATALOG");
        assertThat(call(post(path() + "/courses"), me, course("목록직접", 2)).body().get("source").asText()).isEqualTo("MANUAL");

        Map<String, Object> edited = course("목록넣기 수정", 1);
        edited.put("source", "MANUAL");
        assertThat(call(put("/timetables/courses/" + added.body().get("courseId").asLong()), me, edited).body().get("source").asText()).isEqualTo("CATALOG");

        for (String bad : List.of("AI_TEXT", "AI_IMAGE", "NOPE")) {                             // 하나씩 추가는 직접·목록만
            picked.put("source", bad);
            assertThat(call(post(path() + "/courses"), me, picked).status()).as(bad).isEqualTo(400);
        }
        Res batch = call(post(path() + "/courses/batch"), me, Map.of("source", "CATALOG", "courses", List.of(course("목록여러개", 3))));
        assertThat(batch.status()).isEqualTo(201);
        assertThat(batch.body().get("courses").findValuesAsText("source")).containsExactly("CATALOG", "MANUAL", "CATALOG");
    }

    // ── 범위 ──

    @Test
    void 우리_과_과목은_같은_과만_자동완성은_과와_무관하고_학과가_없어도_됨() throws Exception {
        Member me = student(DEPT);
        two(OTHER_DEPT, List.of(course("목록다른과목", 1)));
        assertThat(names(list(me))).isEmpty();
        assertThat(names(search(me, "목록다른"))).containsExactly("목록다른과목");
        Member none = student(null);
        assertThat(list(none).body().get("department").isNull()).isTrue();
        assertThat(names(list(none))).isEmpty();
        assertThat(names(search(none, "목록다른"))).containsExactly("목록다른과목");
    }

    @Test
    void 지난_학기_없는_학기_다른_학교_관리자_비로그인은_못_봄() throws Exception {
        Member me = student(DEPT);
        two(DEPT, List.of(course("목록범위", 1)));
        String[] bad = {"/timetables/" + (now.year() - 1) + "/" + now.term(), "/timetables/" + now.year() + "/NOPE"};
        for (String p : bad) {
            assertThat(call(get(p + "/catalog/courses"), me, null).status()).isEqualTo(404);
            assertThat(call(get(p + "/catalog/courses/search").param("name", "목록"), me, null).status()).isEqualTo(404);
        }
        Member admin = testMembers.create("ROLE_ADMIN");
        assertThat(list(admin).status()).isEqualTo(404);
        assertThat(search(admin, "목록").status()).isEqualTo(404);
        assertThat(mockMvc.perform(get(path() + "/catalog/courses")).andReturn().getResponse().getStatus()).isEqualTo(401);

        assertThat(names(search(me, "목록"))).containsExactly("목록범위");
        jdbcTemplate.update("UPDATE member SET school_id = (SELECT MIN(school_id) FROM school WHERE school_id <> ?) WHERE member_no = ?", me.getSchool().getSchoolId(), me.getMemberNo());
        assertThat(names(search(me, "목록"))).isEmpty();
        assertThat(names(list(me))).isEmpty();
    }
}
