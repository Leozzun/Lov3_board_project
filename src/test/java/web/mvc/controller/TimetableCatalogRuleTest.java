package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import web.mvc.domain.Member;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.TimetableCourseRepository;
import web.mvc.support.TestMembers;
import web.mvc.util.DepartmentKey;
import web.mvc.util.SemesterCalendar;
import web.mvc.util.TimetableShareHash;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

// 과목 목록 규칙 (CatalogRule, SPEC 7-6): "나 말고 2명"이 묶음 목록·우리 과 과목·학교 전체 자동완성에서 똑같은지, 세지 않는 회원, 관리자 등록분·숨김
@SpringBootTest
@AutoConfigureMockMvc
class TimetableCatalogRuleTest {

    private static final String DEPT = "목록규칙시험과";
    private static final String[] NAMES = {"규칙자료구조", "규칙운영체제", "규칙네트워크"};

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MemberRepository memberRepository;
    @Autowired private TimetableCourseRepository courseRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final List<Long> members = new ArrayList<>();
    private SemesterCalendar.YearTerm now;
    private Member viewer;

    @BeforeEach
    void setUp() {
        now = SemesterCalendar.currentOf(LocalDate.now(ZoneId.of("Asia/Seoul")));
        viewer = student();
    }

    @AfterEach
    void cleanUp() {
        for (Long no : members) jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", no);
        jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no IS NULL AND share_department_key = ?", DepartmentKey.of(DEPT));
        jdbcTemplate.update("DELETE FROM timetable_catalog_hidden WHERE summary = ?", DEPT);
        members.clear();
        testMembers.cleanUp();
    }

    // ── 도우미 ──

    private Member student() {
        Member m = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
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

    private String path() {
        return "/timetables/" + now.year() + "/" + now.term();
    }

    private static Map<String, Object> course(String name, int day) {
        Map<String, Object> c = new HashMap<>();
        c.put("name", name);
        c.put("times", List.of(Map.of("dayOfWeek", day, "startTime", "09:00", "endTime", "10:00")));
        return c;
    }

    private static List<Map<String, Object>> three() {
        return List.of(course(NAMES[0], 1), course(NAMES[1], 2), course(NAMES[2], 3));
    }

    private static String courseKey(int i) {
        return TimetableShareHash.courseKey(hashCourse(i));
    }

    private static TimetableShareHash.Course hashCourse(int i) {
        return new TimetableShareHash.Course(NAMES[i], List.of(new TimetableShareHash.Slot(i + 1, LocalTime.of(9, 0), LocalTime.of(10, 0))));
    }

    private static String bundleKey() {
        return TimetableShareHash.of(List.of(hashCourse(0), hashCourse(1), hashCourse(2)));
    }

    private void addAll(Member m, List<Map<String, Object>> courses) throws Exception {
        assertThat(call(post(path() + "/courses/batch"), m, Map.of("source", "MANUAL", "courses", courses)).status()).isEqualTo(201);
    }

    private void notice(Member m) throws Exception {
        assertThat(call(post("/timetables/catalog/notice"), m, null).status()).isEqualTo(200);
    }

    private void exclude(Member m, boolean on) throws Exception {
        assertThat(call(put("/timetables/catalog/setting"), m, Map.of("excluded", on)).status()).isEqualTo(200);
    }

    private Member owner() throws Exception {
        Member m = student();
        addAll(m, three());
        notice(m);
        return m;
    }

    private List<String> courseKeys(int year, Long schoolId, String name) {
        return courseRepository.findVisibleCourseKeys(schoolId, year, now.term(), null, viewer.getMemberNo(), "%" + name + "%", Pageable.unpaged());
    }

    // 이 회원에게 보이는 것 전부: 묶음 목록 응답 전체, 묶음 key로 바로 연 결과, 우리 과 과목·학교 전체 자동완성 응답 전체
    private record Seen(String list, int preview, int importMerge, JsonNode department, JsonNode school) {

        List<String> departmentKeys() {
            return department.findValuesAsText("key");
        }

        List<String> schoolKeys() {
            return school.findValuesAsText("key");
        }
    }

    private Seen seen(Member m) throws Exception {
        JsonNode list = call(get(path() + "/catalog/timetables"), m, null).body();
        for (JsonNode i : list.get("timetables")) ((com.fasterxml.jackson.databind.node.ObjectNode) i).remove("mine");    // 내 것과 비교한 값이라 내가 바꾸면 달라지는 게 맞음
        int preview = call(get(path() + "/catalog/timetables/" + bundleKey()), m, null).status();
        int bad = call(post(path() + "/catalog/timetables/" + bundleKey() + "/import"), m, Map.of("mode", "X")).status();   // 볼 수 없으면 404, 볼 수 있으면 400
        return new Seen(list.toString(), preview, bad, 
                call(get(path() + "/catalog/courses"), m, null).body().get("courses"), call(get(path() + "/catalog/courses/search").param("name", "규칙"), m, null).body().get("courses"));
    }

    private void assertNothing(Member m) throws Exception {
        Seen s = seen(m);
        assertThat(objectMapper.readTree(s.list()).get("timetables")).isEmpty();
        assertThat(s.preview()).isEqualTo(404);
        assertThat(s.importMerge()).isEqualTo(404);
        assertThat(s.departmentKeys()).isEmpty();
        assertThat(s.schoolKeys()).isEmpty();
    }

    private void assertAll(Member m) throws Exception {
        Seen s = seen(m);
        assertThat(objectMapper.readTree(s.list()).get("timetables").findValuesAsText("key")).containsExactly(bundleKey());
        assertThat(s.preview()).isEqualTo(200);
        assertThat(s.importMerge()).isEqualTo(400);
        assertThat(s.departmentKeys()).containsExactlyInAnyOrder(courseKey(0), courseKey(1), courseKey(2));
        assertThat(s.schoolKeys()).containsExactlyInAnyOrder(courseKey(0), courseKey(1), courseKey(2));
    }

    // 관리자 등록분 (등록 API는 5단계라 DB에 직접). 과목 하나라도 넣으면 보임
    private void admin(String title, String hash, int... courses) {
        jdbcTemplate.update("INSERT INTO timetable_semester (member_no, year, term, reg_date, share_school_id, share_department, share_department_key, share_hash, share_key_version, share_title) VALUES (NULL, ?, ?, NOW(6), ?, ?, ?, ?, ?, ?)",
                now.year(), now.term(), viewer.getSchool().getSchoolId(), DEPT, DepartmentKey.of(DEPT), hash, TimetableShareHash.VERSION, title);
        Long id = jdbcTemplate.queryForObject("SELECT timetable_semester_id FROM timetable_semester WHERE member_no IS NULL AND share_department = ? AND share_title = ?", Long.class, DEPT, title);
        for (int i : courses) {
            jdbcTemplate.update("INSERT INTO timetable_course (timetable_semester_id, name, name_key, course_key, reg_date, mod_date) VALUES (?, ?, ?, ?, NOW(6), NOW(6))", id, NAMES[i], NAMES[i], courseKey(i));
            jdbcTemplate.update("INSERT INTO timetable_course_time (timetable_course_id, day_of_week, start_time, end_time) SELECT MAX(timetable_course_id), ?, '09:00', '10:00' FROM timetable_course WHERE timetable_semester_id = ?", i + 1, id);
        }
    }

    private void hide(String kind, String departmentKey, String key) {
        jdbcTemplate.update("INSERT INTO timetable_catalog_hidden (kind, school_id, year, term, department_key, content_key, key_version, summary, hidden_date) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW(6))",
                kind, viewer.getSchool().getSchoolId(), now.year(), now.term(), departmentKey, key, TimetableShareHash.VERSION, DEPT);
    }

    // ── 나 말고 2명 ──

    @Test
    void 나_말고_2명부터_보이고_2명_아래로_줄면_바로_안_보임() throws Exception {
        assertNothing(viewer);
        Member a = owner();
        assertNothing(viewer);
        Member b = owner();
        assertAll(viewer);
        assertNothing(a);                                                                      // a에게는 나 말고 1명
        assertNothing(b);
        owner();
        assertAll(a);

        Long course = call(get(path()), b, null).body().get("courses").get(0).get("courseId").asLong();
        assertThat(call(delete(path()), a, null).status()).isEqualTo(204);
        assertAll(viewer);
        assertThat(call(delete("/timetables/courses/" + course), b, null).status()).isEqualTo(204);   // 과목 하나만 지움
        Seen s = seen(viewer);
        assertThat(objectMapper.readTree(s.list()).get("timetables")).isEmpty();
        assertThat(s.preview()).isEqualTo(404);
        assertThat(s.schoolKeys()).containsExactlyInAnyOrder(courseKey(1), courseKey(2));
        assertThat(s.departmentKeys()).isEqualTo(s.schoolKeys());
    }

    @Test
    void 내가_넣고_지우기를_반복해도_남이_듣는지_알_수_없음() throws Exception {
        notice(viewer);
        for (int others = 0; others <= 2; others++) {                                          // 듣는 사람이 0명이든 1명이든 2명이든, 내 행동으로 결과가 바뀌지 않아야 함
            if (others > 0) owner();
            Seen before = seen(viewer);
            for (int round = 0; round < 3; round++) {
                addAll(viewer, three());                                                       // 추측한 시간표를 통째로
                assertThat(seen(viewer)).as("%d명, 넣은 뒤", others).isEqualTo(before);
                exclude(viewer, true);
                assertThat(seen(viewer)).isEqualTo(before);
                exclude(viewer, false);
                assertThat(seen(viewer)).isEqualTo(before);
                assertThat(call(delete(path()), viewer, null).status()).isEqualTo(204);
                addAll(viewer, List.of(course(NAMES[round], round + 1)));                      // 과목 하나만
                assertThat(seen(viewer)).as("%d명, 하나만", others).isEqualTo(before);
                assertThat(call(delete(path()), viewer, null).status()).isEqualTo(204);
                assertThat(seen(viewer)).as("%d명, 지운 뒤", others).isEqualTo(before);
            }
            if (others < 2) assertNothing(viewer);
            else assertAll(viewer);
        }
        // 0명일 때와 1명일 때의 404도 똑같음
        Res none = call(get(path() + "/catalog/timetables/" + "0".repeat(64)), viewer, null);
        Member alone = student();
        addAll(alone, List.of(course("규칙혼자", 1), course("규칙혼자2", 2), course("규칙혼자3", 3)));
        notice(alone);
        String key = jdbcTemplate.queryForObject("SELECT share_hash FROM timetable_semester WHERE member_no = ?", String.class, alone.getMemberNo());
        Res one = call(get(path() + "/catalog/timetables/" + key), viewer, null);
        assertThat(one.status()).isEqualTo(none.status()).isEqualTo(404);
        assertThat(one.body().get("message")).isEqualTo(none.body().get("message"));
    }

    @Test
    void 우리_과_과목은_우리_과에서_2명_자동완성은_학교_전체에서_2명() throws Exception {
        owner();
        Member other = owner();
        assertThat(call(put("/members/my"), other, Map.of("department", "목록규칙다른과")).status()).isEqualTo(200);
        Seen s = seen(viewer);
        assertThat(s.departmentKeys()).isEmpty();                                                  // 우리 과에는 1명
        assertThat(s.schoolKeys()).hasSize(3);
        assertThat(s.preview()).isEqualTo(404);
        Long otherSchool = jdbcTemplate.queryForObject("SELECT MIN(school_id) FROM school WHERE school_id <> ?", Long.class, viewer.getSchool().getSchoolId());
        assertThat(courseKeys(now.year(), otherSchool, "규칙")).isEmpty();
        assertThat(courseKeys(now.year() + 1, viewer.getSchool().getSchoolId(), "규칙")).isEmpty();
        assertThat(courseKeys(now.year(), viewer.getSchool().getSchoolId(), "규칙운영")).containsExactly(courseKey(1));
    }

    // ── 세지 않는 회원·과목 ──

    @Test
    void 안내를_안_본_회원_쓰지_않기_정지_탈퇴는_안_셈() throws Exception {
        owner();
        Member unseen = student();
        addAll(unseen, three());
        assertNothing(viewer);                                                                  // 안내 전
        notice(unseen);
        assertAll(viewer);

        exclude(unseen, true);
        assertNothing(viewer);
        addAll(unseen, List.of(course("규칙추가", 5)));                                           // 꺼 둔 채로 과목을 바꿔도
        assertNothing(viewer);
        Long extra = call(get(path()), unseen, null).body().get("courses").get(3).get("courseId").asLong();
        assertThat(call(delete("/timetables/courses/" + extra), unseen, null).status()).isEqualTo(204);
        exclude(unseen, false);
        assertAll(viewer);

        jdbcTemplate.update("UPDATE member SET status = 'SUSPENDED' WHERE member_no = ?", unseen.getMemberNo());
        assertNothing(viewer);
        jdbcTemplate.update("UPDATE member SET status = 'ACTIVE' WHERE member_no = ?", unseen.getMemberNo());
        assertAll(viewer);

        assertThat(call(post("/members/my/withdraw"), unseen, Map.of("pwd", "abcd1234")).status()).isEqualTo(204);
        assertNothing(viewer);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_catalog_setting WHERE member_no = ?", Integer.class, unseen.getMemberNo())).isZero();
    }

    @Test
    void 연락처가_들어간_과목은_안_세고_그_시간표는_묶음이_아님() throws Exception {
        for (int i = 0; i < 2; i++) {
            Member m = student();
            Map<String, Object> contact = course(NAMES[0], 1);
            contact.put("professor", "010-1234-5678");                                         // 2명이 같게 넣어도
            addAll(m, List.of(contact, course(NAMES[1], 2), course(NAMES[2], 3), course("규칙 카톡: abc123", 4)));
            notice(m);
        }
        Seen s = seen(viewer);
        assertThat(objectMapper.readTree(s.list()).get("timetables")).isEmpty();
        assertThat(s.schoolKeys()).containsExactlyInAnyOrder(courseKey(1), courseKey(2));
        assertThat(s.departmentKeys()).isEqualTo(s.schoolKeys());
    }

    // ── 관리자 ──

    @Test
    void 관리자_등록분은_1개여도_보이고_과목만_등록한_것은_묶음이_아님() throws Exception {
        admin("과목 목록", null, 0);
        Seen s = seen(viewer);
        assertThat(objectMapper.readTree(s.list()).get("timetables")).isEmpty();
        assertThat(s.schoolKeys()).containsExactly(courseKey(0));
        assertThat(s.departmentKeys()).containsExactly(courseKey(0));
        admin("1학년 A반", bundleKey(), 0, 1, 2);
        assertAll(viewer);
    }

    @Test
    void 숨긴_묶음과_과목은_같은_내용을_다시_넣어도_안_보임() throws Exception {
        owner();
        owner();
        hide("BUNDLE", DepartmentKey.of(DEPT), bundleKey());
        Seen s = seen(viewer);
        assertThat(objectMapper.readTree(s.list()).get("timetables")).isEmpty();
        assertThat(s.preview()).isEqualTo(404);
        assertThat(s.schoolKeys()).hasSize(3);                                                     // 과목은 그대로
        owner();
        owner();
        admin("1학년 A반", bundleKey(), 0, 1, 2);                                                // 관리자 등록분이어도
        assertThat(seen(viewer).preview()).isEqualTo(404);

        jdbcTemplate.update("DELETE FROM timetable_catalog_hidden WHERE summary = ?", DEPT);
        assertAll(viewer);
        hide("COURSE", "", courseKey(0));
        owner();
        s = seen(viewer);
        assertThat(s.schoolKeys()).containsExactlyInAnyOrder(courseKey(1), courseKey(2));
        assertThat(s.departmentKeys()).isEqualTo(s.schoolKeys());
        assertThat(s.preview()).isEqualTo(404);                                                // 숨긴 과목이 들어 있는 시간표도
    }

    // ── 안내·설정 API ──

    @Test
    void 안내를_본_시각은_처음_한_번만_기록하고_응답에는_안_보냄() throws Exception {
        Res first = call(get("/timetables/catalog/setting"), viewer, null);
        assertThat(first.body().toString()).isEqualTo("{\"noticeSeen\":false,\"excluded\":false}");
        assertThat(call(post("/timetables/catalog/notice"), viewer, null).body().toString()).isEqualTo("{\"noticeSeen\":true,\"excluded\":false}");
        String date = "SELECT notice_date FROM timetable_catalog_setting WHERE member_no = ?";
        Object seenAt = jdbcTemplate.queryForObject(date, Object.class, viewer.getMemberNo());
        assertThat(seenAt).isNotNull();

        assertThat(call(put("/timetables/catalog/setting"), viewer, Map.of("excluded", true)).body().toString()).isEqualTo("{\"noticeSeen\":true,\"excluded\":true}");
        assertThat(call(post("/timetables/catalog/notice"), viewer, null).body().get("excluded").asBoolean()).isTrue();   // 다시 봐도 쓰지 않기는 유지
        assertThat(jdbcTemplate.queryForObject(date, Object.class, viewer.getMemberNo())).isEqualTo(seenAt);
        assertThat(call(put("/timetables/catalog/setting"), viewer, Map.of()).status()).isEqualTo(400);

        Member direct = student();                                                              // 안내 전에 바로 쓰지 않기
        exclude(direct, true);
        assertThat(jdbcTemplate.queryForObject(date, Object.class, direct.getMemberNo())).isNotNull();

        Member admin = testMembers.create("ROLE_ADMIN");
        assertThat(call(get("/timetables/catalog/setting"), admin, null).status()).isEqualTo(200);
        assertThat(call(post("/timetables/catalog/notice"), admin, null).status()).isEqualTo(400);   // 학교가 없음
        assertThat(mockMvc.perform(get("/timetables/catalog/setting")).andReturn().getResponse().getStatus()).isEqualTo(401);
    }
}
