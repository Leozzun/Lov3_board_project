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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

// U4-6 5단계: 관리자 시간표 탭 API. 관리자 등록분은 1개여도 회원 목록에 보이고, 숨기면 바로 빠지는지. 응답에 회원 정보·인원수 없음
@SpringBootTest
@AutoConfigureMockMvc
class AdminTimetableApiTest {

    private static final String DEPT = "관리자시간표시험과";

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
        Member probe = student();
        schoolId = jdbcTemplate.queryForObject("SELECT school_id FROM member WHERE member_no = ?", Long.class, probe.getMemberNo());
    }

    @AfterEach
    void cleanUp() {
        for (Long no : members) jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", no);
        jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no IS NULL AND share_department_key = ?", DepartmentKey.of(DEPT));
        jdbcTemplate.update("DELETE FROM timetable_catalog_hidden WHERE summary LIKE '%관리자시험%'");
        members.clear();
        testMembers.cleanUp();
    }

    // ── 도우미 ──

    private Member student() {
        Member m = testMembers.create("ROLE_USER");
        m.setDepartment(DEPT);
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

    private static Map<String, Object> course(String name, int day) {
        Map<String, Object> c = new HashMap<>();
        c.put("name", name);
        c.put("times", List.of(Map.of("dayOfWeek", day, "startTime", "09:00", "endTime", "10:00")));
        return c;
    }

    private Map<String, Object> entry(String title, List<Map<String, Object>> courses) {
        Map<String, Object> e = new HashMap<>();
        e.put("schoolId", schoolId);
        e.put("year", now.year());
        e.put("term", now.term());
        e.put("department", DEPT);
        e.put("title", title);
        e.put("courses", courses);
        return e;
    }

    private Res adminView(String department) throws Exception {
        MockHttpServletRequestBuilder b = get("/admin/timetables").param("schoolId", String.valueOf(schoolId))
                .param("year", String.valueOf(now.year())).param("term", now.term());
        if (department != null) b.param("department", department);
        return call(b, admin, null);
    }

    private Res hide(String kind, String key) throws Exception {
        Map<String, Object> h = new HashMap<>(Map.of("schoolId", schoolId, "year", now.year(), "term", now.term(), "kind", kind, "key", key));
        h.put("department", DEPT);
        return call(post("/admin/timetables/hidden"), admin, h);
    }

    private String path() {
        return "/timetables/" + now.year() + "/" + now.term();
    }

    private List<String> memberCourses(Member m) throws Exception {
        Res r = call(get(path() + "/catalog/courses"), m, null);
        assertThat(r.status()).isEqualTo(200);
        return r.body().get("courses").findValuesAsText("name");
    }

    private List<String> memberSearch(Member m, String name) throws Exception {
        Res r = call(get(path() + "/catalog/courses/search").param("name", name), m, null);
        assertThat(r.status()).isEqualTo(200);
        return r.body().get("courses").findValuesAsText("name");
    }

    private JsonNode memberBundles(Member m) throws Exception {
        Res r = call(get(path() + "/catalog/timetables"), m, null);
        assertThat(r.status()).isEqualTo(200);
        return r.body().get("timetables");
    }

    private static String keyOf(JsonNode list, String name) {
        for (JsonNode n : list) if (name.equals(n.get("name").asText())) return n.get("key").asText();
        throw new AssertionError(name + " 없음");
    }

    private void owner(List<Map<String, Object>> courses) throws Exception {
        Member m = student();
        assertThat(call(post(path() + "/courses/batch"), m, Map.of("courses", courses)).status()).isEqualTo(201);
        assertThat(call(post("/timetables/catalog/notice"), m, null).status()).isEqualTo(200);
    }

    // ── 관리자 등록분 ──

    @Test
    void 관리자가_넣은_과목은_1개여도_회원_목록과_자동완성에_보이고_숨기면_바로_빠짐() throws Exception {
        Member me = student();
        Res created = call(post("/admin/timetables"), admin, entry(null, List.of(course("관리자시험 자료구조", 1))));
        assertThat(created.status()).isEqualTo(201);
        assertThat(created.body().get("courseList").asBoolean()).isTrue();
        assertThat(created.body().get("title").asText()).isEqualTo("과목 목록");

        assertThat(memberCourses(me)).containsExactly("관리자시험 자료구조");
        assertThat(memberSearch(me, "관리자시험")).containsExactly("관리자시험 자료구조");

        JsonNode view = adminView(DEPT).body();
        String key = keyOf(view.get("courses"), "관리자시험 자료구조");
        assertThat(view.get("courses").get(0).get("official").asBoolean()).isTrue();

        Res hidden = hide("COURSE", key);
        assertThat(hidden.status()).isEqualTo(201);
        assertThat(hidden.body().get("summary").asText()).isEqualTo("관리자시험 자료구조 · 월 09:00~10:00");
        assertThat(memberCourses(me)).isEmpty();
        assertThat(memberSearch(me, "관리자시험")).isEmpty();
        view = adminView(DEPT).body();
        assertThat(view.get("courses").findValuesAsText("name")).doesNotContain("관리자시험 자료구조");
        assertThat(view.get("hidden").findValuesAsText("summary")).contains("관리자시험 자료구조 · 월 09:00~10:00");
        assertThat(view.get("entries").get(0).get("courses").findValuesAsText("name")).containsExactly("관리자시험 자료구조");   // 등록분은 그대로

        assertThat(hide("COURSE", key).status()).isEqualTo(201);                               // 두 번 숨겨도 그대로
        assertThat(call(delete("/admin/timetables/hidden/" + hidden.body().get("id").asLong()), admin, null).status()).isEqualTo(204);
        assertThat(memberCourses(me)).containsExactly("관리자시험 자료구조");
    }

    @Test
    void 관리자_묶음은_1과목이어도_보이고_숨긴_과목이_든_묶음은_같이_빠짐() throws Exception {
        Member me = student();
        assertThat(call(post("/admin/timetables"), admin, entry("1학년 A반", List.of(course("관리자시험 운영체제", 2)))).status()).isEqualTo(201);
        JsonNode bundles = memberBundles(me);
        assertThat(bundles).hasSize(1);
        assertThat(bundles.get(0).get("titles").toString()).isEqualTo("[\"1학년 A반\"]");
        assertThat(bundles.get(0).get("official").asBoolean()).isTrue();

        // 과목을 숨기면 그 과목이 든 묶음도 빠짐
        String courseKey = keyOf(adminView(DEPT).body().get("courses"), "관리자시험 운영체제");
        Res h = hide("COURSE", courseKey);
        assertThat(memberBundles(me)).isEmpty();
        assertThat(adminView(DEPT).body().get("bundles")).isEmpty();
        call(delete("/admin/timetables/hidden/" + h.body().get("id").asLong()), admin, null);
        assertThat(memberBundles(me)).hasSize(1);

        // 묶음 숨김
        String bundleKey = adminView(DEPT).body().get("bundles").get(0).get("key").asText();
        Res hb = hide("BUNDLE", bundleKey);
        assertThat(hb.status()).isEqualTo(201);
        assertThat(hb.body().get("summary").asText()).isEqualTo("1학년 A반 — 관리자시험 운영체제");
        assertThat(memberBundles(me)).isEmpty();
        assertThat(memberCourses(me)).containsExactly("관리자시험 운영체제");                     // 과목은 그대로
    }

    private static Map<String, Object> origin(Map<String, Object> c, String key) {
        c.put("originKey", key);
        return c;
    }

    private static Map<String, Object> at(String name, int day, String start, String end) {
        Map<String, Object> c = course(name, day);
        c.put("times", List.of(Map.of("dayOfWeek", day, "startTime", start, "endTime", end)));
        return c;
    }

    @Test
    void 숨긴_관리자_묶음은_고쳐도_계속_숨기고_해제해야_보임() throws Exception {
        Member me = student();
        long id = call(post("/admin/timetables"), admin, entry("1학년 A반", List.of(course("관리자시험 운영체제", 2)))).body().get("id").asLong();
        hide("BUNDLE", adminView(DEPT).body().get("bundles").get(0).get("key").asText());
        assertThat(call(put("/admin/timetables/" + id), admin, Map.of("title", "1학년 B반",
                "courses", List.of(course("관리자시험 운영체제", 2), course("관리자시험 선형대수", 3)))).status()).isEqualTo(200);
        assertThat(memberBundles(me)).isEmpty();
        JsonNode hidden = adminView(DEPT).body().get("hidden");
        assertThat(hidden).hasSize(1);                                                  // 옛 내용은 아무도 안 써서 옮김
        assertThat(hidden.get(0).get("summary").asText()).isEqualTo("1학년 B반 — 관리자시험 선형대수, 관리자시험 운영체제");
        call(delete("/admin/timetables/hidden/" + hidden.get(0).get("id").asLong()), admin, null);
        assertThat(memberBundles(me).get(0).get("titles").toString()).isEqualTo("[\"1학년 B반\"]");
    }

    @Test
    void 숨긴_관리자_과목은_시간을_고쳐도_계속_숨기고_다른_과목은_그대로() throws Exception {
        Member me = student();
        JsonNode entry = call(post("/admin/timetables"), admin, entry(null, List.of(course("관리자시험 자료구조", 1), course("관리자시험 영어", 5)))).body();
        String key = entry.get("courses").get(0).get("key").asText();
        String other = entry.get("courses").get(1).get("key").asText();
        hide("COURSE", key);
        // 순서를 바꾸고 시간도 고침 → originKey로 이어짐
        Res r = call(put("/admin/timetables/" + entry.get("id").asLong()), admin, Map.of("courses",
                List.of(origin(course("관리자시험 영어", 5), other), origin(at("관리자시험 자료구조", 1, "10:00", "11:00"), key))));
        assertThat(r.status()).isEqualTo(200);
        assertThat(memberCourses(me)).containsExactly("관리자시험 영어");
        JsonNode hidden = adminView(DEPT).body().get("hidden");
        assertThat(hidden).hasSize(1);
        assertThat(hidden.get(0).get("summary").asText()).isEqualTo("관리자시험 자료구조 · 월 10:00~11:00");
        call(delete("/admin/timetables/hidden/" + hidden.get(0).get("id").asLong()), admin, null);
        assertThat(memberCourses(me)).containsExactlyInAnyOrder("관리자시험 영어", "관리자시험 자료구조");
    }

    @Test
    void 옛_내용을_회원이_아직_쓰면_옛_숨김도_남음() throws Exception {
        owner(List.of(course("관리자시험 같은과목", 4)));
        owner(List.of(course("관리자시험 같은과목", 4)));
        JsonNode entry = call(post("/admin/timetables"), admin, entry(null, List.of(course("관리자시험 같은과목", 4)))).body();
        String key = entry.get("courses").get(0).get("key").asText();
        hide("COURSE", key);
        call(put("/admin/timetables/" + entry.get("id").asLong()), admin, Map.of("courses", List.of(origin(at("관리자시험 같은과목", 4, "13:00", "14:00"), key))));
        Member viewer = student();
        assertThat(memberCourses(viewer)).doesNotContain("관리자시험 같은과목");          // 회원 것도, 고친 관리자 것도 숨김
        assertThat(adminView(DEPT).body().get("hidden")).hasSize(2);
    }

    @Test
    void 수정하면_바로_바뀌고_삭제하면_빠짐() throws Exception {
        Member me = student();
        long id = call(post("/admin/timetables"), admin, entry("1학년 A반", List.of(course("관리자시험 알고리즘", 3)))).body().get("id").asLong();
        Res updated = call(put("/admin/timetables/" + id), admin, Map.of("title", "1학년 B반",
                "courses", List.of(course("관리자시험 알고리즘", 3), course("관리자시험 이산수학", 4))));
        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.body().get("courses").findValuesAsText("name")).containsExactly("관리자시험 알고리즘", "관리자시험 이산수학");
        JsonNode bundles = memberBundles(me);
        assertThat(bundles.get(0).get("titles").toString()).isEqualTo("[\"1학년 B반\"]");
        assertThat(bundles.get(0).get("courseNames").toString()).isEqualTo("[\"관리자시험 알고리즘\",\"관리자시험 이산수학\"]");

        assertThat(call(delete("/admin/timetables/" + id), admin, null).status()).isEqualTo(204);
        assertThat(memberBundles(me)).isEmpty();
        assertThat(memberCourses(me)).isEmpty();
        assertThat(call(delete("/admin/timetables/" + id), admin, null).status()).isEqualTo(404);
    }

    @Test
    void 과목_목록은_더해지고_같은_과목은_거부() throws Exception {
        assertThat(call(post("/admin/timetables"), admin, entry(null, List.of(course("관리자시험 가", 1)))).status()).isEqualTo(201);
        Res second = call(post("/admin/timetables"), admin, entry(" ", List.of(course("관리자시험 나", 2))));
        assertThat(second.body().get("courses").findValuesAsText("name")).containsExactly("관리자시험 가", "관리자시험 나");
        Res dup = call(post("/admin/timetables"), admin, entry(null, List.of(course("관리자시험  가", 1))));
        assertThat(dup.status()).isEqualTo(400);
        assertThat(dup.body().get("message").asText()).contains("이미 있어요");
        JsonNode entries = adminView(DEPT).body().get("entries");
        assertThat(entries).hasSize(1);
        assertThat(adminView(null).body().get("departments").toString()).contains(DEPT);
    }

    @Test
    void 잘못된_요청() throws Exception {
        assertThat(call(post("/admin/timetables"), admin, entry("1학년 A반", List.of(course("관리자시험 가", 1)))).status()).isEqualTo(201);
        assertThat(call(post("/admin/timetables"), admin, entry(" 1학년  a반", List.of(course("관리자시험 나", 1)))).status()).isEqualTo(409);
        assertThat(call(post("/admin/timetables"), admin, entry("과목 목록", List.of(course("관리자시험 나", 1)))).status()).isEqualTo(400);
        assertThat(call(post("/admin/timetables"), admin, entry("1학년 C반", List.of())).status()).isEqualTo(400);
        Map<String, Object> noDept = entry("1학년 D반", List.of(course("관리자시험 나", 1)));
        noDept.put("department", " ");
        assertThat(call(post("/admin/timetables"), admin, noDept).status()).isEqualTo(400);
        Map<String, Object> badSource = entry("1학년 E반", List.of(course("관리자시험 나", 1)));
        badSource.put("source", "CATALOG");
        assertThat(call(post("/admin/timetables"), admin, badSource).status()).isEqualTo(400);
        assertThat(hide("COURSE", "0".repeat(64)).status()).isEqualTo(404);
        assertThat(hide("COURSE", "xyz").status()).isEqualTo(404);
        assertThat(call(put("/admin/timetables/999999999"), admin, Map.of("title", "x", "courses", List.of(course("관리자시험 나", 1)))).status()).isEqualTo(404);
    }

    @Test
    void 회원은_못_씀() throws Exception {
        Member m = student();
        assertThat(call(get("/admin/timetables").param("schoolId", String.valueOf(schoolId)).param("year", String.valueOf(now.year())).param("term", now.term()), m, null).status()).isEqualTo(403);
        assertThat(call(post("/admin/timetables"), m, entry("1학년 A반", List.of(course("관리자시험 가", 1)))).status()).isEqualTo(403);
        assertThat(call(post("/admin/timetables/hidden"), m, Map.of("kind", "COURSE", "key", "0".repeat(64))).status()).isEqualTo(403);
    }

    // ── 회원이 넣은 것 ──

    @Test
    void 회원_과목은_2명이어야_관리자_목록에_보이고_1명이면_숨길_수도_없음() throws Exception {
        owner(List.of(course("관리자시험 혼자과목", 5)));
        JsonNode view = adminView(DEPT).body();
        assertThat(view.get("courses").findValuesAsText("name")).doesNotContain("관리자시험 혼자과목");
        String key = web.mvc.util.TimetableShareHash.courseKey(new web.mvc.util.TimetableShareHash.Course("관리자시험 혼자과목",
                List.of(new web.mvc.util.TimetableShareHash.Slot(5, java.time.LocalTime.of(9, 0), java.time.LocalTime.of(10, 0)))));
        assertThat(hide("COURSE", key).status()).isEqualTo(404);

        owner(List.of(course("관리자시험 혼자과목", 5)));
        view = adminView(DEPT).body();
        assertThat(view.get("courses").findValuesAsText("name")).contains("관리자시험 혼자과목");
        assertThat(hide("COURSE", key).status()).isEqualTo(201);
        Member third = student();
        assertThat(memberCourses(third)).doesNotContain("관리자시험 혼자과목");
    }

    @Test
    void 응답_필드는_고정이고_회원_정보와_인원수가_없음() throws Exception {
        owner(List.of(course("관리자시험 가", 1), course("관리자시험 나", 2), course("관리자시험 다", 3)));
        owner(List.of(course("관리자시험 가", 1), course("관리자시험 나", 2), course("관리자시험 다", 3)));
        call(post("/admin/timetables"), admin, entry("1학년 A반", List.of(course("관리자시험 라", 4))));
        JsonNode view = adminView(DEPT).body();
        List<String> top = new ArrayList<>();
        view.fieldNames().forEachRemaining(top::add);
        assertThat(top).containsExactlyInAnyOrder("department", "departments", "entries", "bundles", "courses", "hidden");
        assertThat(view.get("bundles")).hasSize(2);
        List<String> entry = new ArrayList<>();
        view.get("entries").get(0).fieldNames().forEachRemaining(entry::add);
        assertThat(entry).containsExactlyInAnyOrder("id", "title", "courseList", "courses");
        String text = view.toString();
        assertThat(text).doesNotContainIgnoringCase("member", "semester", "count", "users", "grade");
        for (Long no : members) assertThat(text).doesNotContain("\"" + no + "\"");
    }
}
