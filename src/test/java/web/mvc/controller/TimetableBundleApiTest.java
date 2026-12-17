package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import web.mvc.domain.Member;
import web.mvc.dto.timetable.ImportReqDto;
import web.mvc.exception.TimetableException;
import web.mvc.repository.MemberRepository;
import web.mvc.service.TimetableBundleService;
import web.mvc.support.TestMembers;
import web.mvc.util.DepartmentKey;
import web.mvc.util.SemesterCalendar;
import web.mvc.util.TimetableShareHash;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

// U4-6: 우리 과 시간표 목록·미리보기·가져오기 (나 말고 2명, 응답 필드 고정, 범위 밖은 같은 404, 2명 이상 같은 값만 채우기, 합치기·덮어쓰기)
@SpringBootTest
@AutoConfigureMockMvc
class TimetableBundleApiTest {

    private static final String DEPT = "공유목록시험과";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MemberRepository memberRepository;
    @Autowired private TimetableBundleService bundleService;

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
        jdbcTemplate.update("DELETE FROM timetable_catalog_hidden WHERE summary = ?", DEPT);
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

    private static Map<String, Object> course(String name, String room, int day, String start, String end) {
        Map<String, Object> c = new HashMap<>();
        c.put("name", name);
        c.put("room", room);
        c.put("times", day == 0 ? List.of() : List.of(Map.of("dayOfWeek", day, "startTime", start, "endTime", end)));
        return c;
    }

    private static List<Map<String, Object>> three(String prefix) {
        return List.of(course(prefix + "자료구조", "101", 1, "09:00", "10:00"), course(prefix + "운영체제", "102", 2, "09:00", "10:00"),
                course(prefix + "네트워크", "103", 3, "09:00", "10:00"));
    }

    private String path() {
        return "/timetables/" + now.year() + "/" + now.term();
    }

    private void addAll(Member m, List<Map<String, Object>> courses) throws Exception {
        assertThat(call(post(path() + "/courses/batch"), m, Map.of("source", "MANUAL", "courses", courses)).status()).isEqualTo(201);
    }

    // 안내를 봤음 / 쓰지 않기
    private void setting(Member m, boolean counted) throws Exception {
        assertThat(call(post("/timetables/catalog/notice"), m, null).status()).isEqualTo(200);
        assertThat(call(put("/timetables/catalog/setting"), m, Map.of("excluded", !counted)).status()).isEqualTo(200);
    }

    private Member owner(List<Map<String, Object>> courses) throws Exception {
        Member m = student();
        addAll(m, courses);
        setting(m, true);
        return m;
    }

    // 같은 시간표를 넣은 회원 2명 (첫 번째를 돌려줌)
    private Member sharing(String prefix) throws Exception {
        Member m = owner(three(prefix));
        owner(three(prefix));
        return m;
    }

    private JsonNode list(Member m) throws Exception {
        Res r = call(get(path() + "/catalog/timetables"), m, null);
        assertThat(r.status()).isEqualTo(200);
        return r.body().get("timetables");
    }

    private String hash(Member m) {
        return jdbcTemplate.queryForObject("SELECT share_hash FROM timetable_semester WHERE member_no = ? AND year = ? AND term = ?", String.class, m.getMemberNo(), now.year(), now.term());
    }

    private Res preview(Member m, String key) throws Exception {
        return call(get(path() + "/catalog/timetables/" + key), m, null);
    }

    private Res merge(Member m, String key) throws Exception {
        return call(post(path() + "/catalog/timetables/" + key + "/import"), m, Map.of("mode", "MERGE"));
    }

    private Res replace(Member m, String key, int courses, int grades) throws Exception {
        return call(post(path() + "/catalog/timetables/" + key + "/import"), m, Map.of("mode", "REPLACE", "expectedCourses", courses, "expectedGrades", grades));
    }

    private static List<String> fields(JsonNode n) {
        List<String> names = new ArrayList<>();
        n.fieldNames().forEachRemaining(names::add);
        return names;
    }

    // 관리자 등록 학과 시간표 (등록 API는 6단계라 DB에 직접)
    private String adminTimetable(Long schoolId, String title, String prefix, String professor) {
        List<TimetableShareHash.Course> input = new ArrayList<>();
        for (Map<String, Object> c : three(prefix)) {
            Map<?, ?> t = (Map<?, ?>) ((List<?>) c.get("times")).get(0);
            input.add(new TimetableShareHash.Course((String) c.get("name"),
                    List.of(new TimetableShareHash.Slot((Integer) t.get("dayOfWeek"), LocalTime.of(9, 0), LocalTime.of(10, 0)))));
        }
        String hash = TimetableShareHash.of(input);
        jdbcTemplate.update("INSERT INTO timetable_semester (member_no, year, term, reg_date, share_school_id, share_department, share_department_key, share_hash, share_title) "
                + "VALUES (NULL, ?, ?, NOW(6), ?, ?, ?, ?, ?)", now.year(), now.term(), schoolId, DEPT, DepartmentKey.of(DEPT), hash, title);
        Long id = jdbcTemplate.queryForObject("SELECT timetable_semester_id FROM timetable_semester WHERE member_no IS NULL AND share_department_key = ? AND share_title = ?", Long.class, DepartmentKey.of(DEPT), title);
        for (TimetableShareHash.Course c : input) {
            jdbcTemplate.update("INSERT INTO timetable_course (timetable_semester_id, name, room, professor, credit, major, exclude_from_gpa, color_index, source, reg_date, mod_date) VALUES (?, ?, ?, ?, 3.0, 0, 0, 0, 'MANUAL', NOW(6), NOW(6))", id, c.name(), "학과강의실", professor);
            jdbcTemplate.update("INSERT INTO timetable_course_time (timetable_course_id, day_of_week, start_time, end_time) SELECT MAX(timetable_course_id), ?, '09:00', '10:00' FROM timetable_course WHERE timetable_semester_id = ?", c.times().get(0).dayOfWeek(), id);
        }
        return hash;
    }

    // ── 목록 ──

    @Test
    void 관리자_등록분이_먼저_제목순이고_나머지는_이름순_인원수로_정렬하지_않음() throws Exception {
        Member me = student();
        sharing("나");
        sharing("다");
        owner(three("다"));
        adminTimetable(me.getSchool().getSchoolId(), "1학년 B반", "라", "학과교수");                     // 관리자 것만 있는 시간표
        String admin = adminTimetable(me.getSchool().getSchoolId(), "1학년 A반", "마", "학과교수");
        sharing("마");                                                                                // A반과 같은 시간표

        JsonNode list = list(me);
        assertThat(list.findValuesAsText("official")).containsExactly("true", "true", "false", "false");
        assertThat(list.get(0).get("titles").get(0).asText()).isEqualTo("1학년 A반");
        assertThat(list.get(0).get("key").asText()).isEqualTo(admin);
        assertThat(list.get(1).get("titles").get(0).asText()).isEqualTo("1학년 B반");
        assertThat(list.get(2).get("courseNames").get(0).asText()).startsWith("나");                    // "다"가 3명이지만 이름순
        assertThat(list.get(3).get("courseNames").get(0).asText()).startsWith("다");
        assertThat(list.get(2).get("titles")).isEmpty();
        assertThat(list.get(0).get("credits").decimalValue()).isEqualByComparingTo("9");
        assertThat(preview(me, admin).body().get("courses").get(0).get("professor").asText()).isEqualTo("학과교수");   // 관리자 등록분 내용이 우선
    }

    @Test
    void 응답_필드는_정해진_것만_회원_번호_학기_번호_시각_인원수_없음() throws Exception {
        Member owner = sharing("가");
        Member me = student();
        Res list = call(get(path() + "/catalog/timetables"), me, null);
        assertThat(fields(list.body())).containsExactlyInAnyOrder("department", "timetables");
        assertThat(fields(list.body().get("timetables").get(0))).containsExactlyInAnyOrder("key", "official", "titles", "mine", "credits", "courseNames");

        JsonNode p = preview(me, hash(owner)).body();
        assertThat(fields(p)).containsExactlyInAnyOrder("key", "official", "titles", "mine", "credits", "courses", "replace");
        assertThat(fields(p.get("courses").get(0))).containsExactlyInAnyOrder("name", "professor", "room", "credit", "times");
        assertThat(fields(p.get("courses").get(0).get("times").get(0))).containsExactlyInAnyOrder("dayOfWeek", "startTime", "endTime");
        assertThat(fields(p.get("replace"))).containsExactlyInAnyOrder("courses", "grades");
        for (JsonNode body : List.of(list.body(), p)) {
            assertThat(body.toString()).doesNotContainIgnoringCase("member", "semester", "date", "users", "count", "grade\"", "courseId", owner.getName(), owner.getId());
        }
    }

    @Test
    void 학과가_없으면_빈_목록과_null_지난_학기_목록은_404() throws Exception {
        sharing("가");
        Member me = student();
        assertThat(call(put("/members/my"), me, Map.of("department", "")).status()).isEqualTo(200);
        Res r = call(get(path() + "/catalog/timetables"), me, null);
        assertThat(r.body().get("department").isNull()).isTrue();
        assertThat(r.body().get("timetables")).isEmpty();
        assertThat(call(get("/timetables/" + (now.year() - 1) + "/SPRING/catalog/timetables"), me, null).status()).isEqualTo(404);
    }

    // ── key API 범위 ──

    private void assertSame404(Member viewer, String key, String expected) throws Exception {
        for (Res r : List.of(preview(viewer, key), merge(viewer, key), replace(viewer, key, 0, 0))) {
            assertThat(r.status()).isEqualTo(404);
            assertThat(r.body().get("message").asText()).isEqualTo(expected);
            assertThat(fields(r.body())).doesNotContain("key");
        }
    }

    @Test
    void 다른_학교_학과_학기_없는_key는_모두_같은_404() throws Exception {
        Member owner = sharing("가");
        String key = hash(owner);
        Member me = student();
        assertThat(preview(me, key).status()).isEqualTo(200);
        String message = preview(me, "0".repeat(64)).body().get("message").asText();

        assertSame404(me, "0".repeat(64), message);                                       // 없는 key
        assertSame404(me, key.toUpperCase(Locale.ROOT).equals(key) ? "x" : key.toUpperCase(Locale.ROOT), message);   // 형식이 다른 key

        Member otherDept = student();
        otherDept.setDepartment("전혀다른과");
        memberRepository.save(otherDept);
        assertSame404(otherDept, key, message);
        Member noDept = student();
        noDept.setDepartment(null);
        memberRepository.save(noDept);
        assertSame404(noDept, key, message);

        Member otherSchool = student();
        Long school = jdbcTemplate.queryForObject("SELECT MIN(school_id) FROM school WHERE school_id <> ?", Long.class, owner.getSchool().getSchoolId());
        jdbcTemplate.update("UPDATE member SET school_id = ? WHERE member_no = ?", school, otherSchool.getMemberNo());
        assertSame404(otherSchool, key, message);

        for (String p : List.of((now.year() + 1) + "/" + now.term(), (now.year() - 1) + "/" + now.term(), now.year() + "/AUTUMN")) {   // 다른 학기·지난 학기·없는 학기
            Res r = call(get("/timetables/" + p + "/catalog/timetables/" + key), me, null);
            assertThat(r.status()).isEqualTo(404);
            assertThat(r.body().get("message").asText()).isEqualTo(message);
            assertThat(call(post("/timetables/" + p + "/catalog/timetables/" + key + "/import"), me, Map.of("mode", "MERGE")).status()).isEqualTo(404);
        }
    }

    @Test
    void 미인증과_정지는_필터가_먼저_막고_서비스도_404() throws Exception {
        Member owner = sharing("가");
        String key = hash(owner);
        Member unverified = testMembers.createUnverified();
        unverified.setDepartment(DEPT);
        memberRepository.save(unverified);
        Member suspended = student();
        suspended.setStatus(Member.STATUS_SUSPENDED);
        memberRepository.save(suspended);
        assertThat(preview(unverified, key).status()).isEqualTo(403);
        assertThat(preview(suspended, key).status()).isEqualTo(401);

        ImportReqDto merge = new ImportReqDto();
        merge.setMode("MERGE");
        for (Member m : List.of(unverified, suspended, testMembers.create("ROLE_ADMIN"))) {       // 관리자는 학교가 없음
            for (ThrowingCallable c : List.<ThrowingCallable>of(() -> bundleService.getPreview(m.getMemberNo(), now.year(), now.term(), key),
                    () -> bundleService.importTo(m.getMemberNo(), now.year(), now.term(), key, merge),
                    () -> bundleService.getList(m.getMemberNo(), now.year(), now.term()))) {
                assertThatThrownBy(c::call).isInstanceOfSatisfying(TimetableException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
            }
        }
    }

    private interface ThrowingCallable {
        void call() throws Throwable;
    }

    @Test
    void 숨겼거나_쓰지_않기를_켠_시간표는_목록에_없고_key도_404() throws Exception {
        Member owner = sharing("가");
        String key = hash(owner);
        Member me = student();
        String message = preview(me, "0".repeat(64)).body().get("message").asText();
        jdbcTemplate.update("INSERT INTO timetable_catalog_hidden (kind, school_id, year, term, department_key, content_key, key_version, summary, hidden_date) "
                + "SELECT 'BUNDLE', share_school_id, year, term, share_department_key, share_hash, share_key_version, ?, NOW(6) FROM timetable_semester WHERE member_no = ?", DEPT, owner.getMemberNo());
        assertThat(list(me)).isEmpty();
        assertSame404(me, key, message);
        jdbcTemplate.update("DELETE FROM timetable_catalog_hidden WHERE summary = ?", DEPT);
        assertThat(list(me)).hasSize(1);
        setting(owner, false);
        assertThat(list(me)).isEmpty();
        assertSame404(me, key, message);
    }

    // ── 가져오기 ──

    private static Map<String, Object> detail(String professor, String room, Double credit) {
        Map<String, Object> c = course("자료구조", room, 1, "09:00", "10:00");
        c.put("professor", professor);
        if (credit != null) c.put("credit", credit);
        c.put("major", true);
        c.put("colorIndex", 7);
        return c;
    }

    private Member detailOwner(String professor, String room, Double credit) throws Exception {
        return owner(List.of(detail(professor, room, credit), course("운영체제", "102", 2, "09:00", "10:00"), course("네트워크", null, 3, "09:00", "10:00")));
    }

    private JsonNode courseOf(JsonNode preview, String name) {
        for (JsonNode c : preview.get("courses")) if (c.get("name").asText().equals(name)) return c;
        throw new AssertionError(name);
    }

    @Test
    void 교수_강의실_학점은_나_말고_2명이_같을_때만_채움() throws Exception {
        Member a = detailOwner("김교수", "공학관 301", 2.0);
        detailOwner("박교수", "공301", 2.5);
        String key = hash(a);
        Member me = detailOwner("김교수", "공학관 301", 2.0);                                   // 나와 1명만 같은 값은 안 보임 (내 것은 안 셈)
        JsonNode c = courseOf(preview(me, key).body(), "자료구조");
        for (String f : List.of("professor", "room", "credit")) assertThat(c.get(f).isNull()).as(f).isTrue();
        assertThat(preview(me, key).body().get("credits").isNull()).isTrue();                   // 모르는 학점이 있으면 합계도 없음
        assertThat(list(me).get(0).get("credits").isNull()).isTrue();
        assertThat(courseOf(preview(me, key).body(), "운영체제").get("room").asText()).isEqualTo("102");

        detailOwner("김 교수", "공학관301", 2.0);                                               // 띄어쓰기는 무시
        c = courseOf(preview(me, key).body(), "자료구조");
        assertThat(c.get("professor").asText()).isIn("김교수", "김 교수");
        assertThat(c.get("room").asText()).isIn("공학관 301", "공학관301");
        assertThat(c.get("credit").decimalValue()).isEqualByComparingTo("2");
        assertThat(list(me).get(0).get("credits").decimalValue()).isEqualByComparingTo("8");

        detailOwner("박교수", "공301", 2.5);                                                    // 2:2면 비움
        c = courseOf(preview(me, key).body(), "자료구조");
        for (String f : List.of("professor", "room", "credit")) assertThat(c.get(f).isNull()).as(f).isTrue();
    }

    private Map<String, Object> saved(Member m, String name) {
        return jdbcTemplate.queryForMap("SELECT c.* FROM timetable_course c JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id WHERE s.member_no = ? AND c.name = ?", m.getMemberNo(), name);
    }

    @Test
    void 합치기는_같은_이름을_건너뛰고_겹침을_알려주고_성적과_전공은_안_가져옴() throws Exception {
        Member a = detailOwner("김교수", "101", 2.5);
        detailOwner("김교수", "202", 2.5);
        Long graded = ((Number) saved(a, "자료구조").get("timetable_course_id")).longValue();
        assertThat(call(put("/timetables/courses/" + graded + "/grade"), a, Map.of("grade", "A+", "excludeFromGpa", true)).status()).isEqualTo(200);

        Member me = student();
        addAll(me, List.of(course("운영 체제", null, 5, "09:00", "10:00"), course("영어", null, 1, "09:30", "11:00")));
        Res r = merge(me, hash(a));
        assertThat(r.status()).isEqualTo(200);
        assertThat(fields(r.body())).containsExactlyInAnyOrder("added", "skipped", "creditUnknown", "removedCourses", "removedGrades", "overlaps", "timetable");
        assertThat(r.body().get("added").asInt()).isEqualTo(2);
        assertThat(r.body().get("skipped")).hasSize(1);
        assertThat(r.body().get("skipped").get(0).asText()).isEqualTo("운영체제");
        assertThat(r.body().get("overlaps")).hasSize(1);
        assertThat(r.body().get("overlaps").get(0).get("course").asText()).isEqualTo("자료구조");
        assertThat(r.body().get("overlaps").get(0).get("existing").asText()).isEqualTo("영어");
        assertThat(r.body().get("removedCourses").asInt()).isZero();
        assertThat(r.body().get("timetable").get("courses")).hasSize(4);

        Map<String, Object> copied = saved(me, "자료구조");
        assertThat(copied.get("grade")).isNull();
        assertThat(copied.get("exclude_from_gpa").toString()).isIn("false", "0");
        assertThat(copied.get("major").toString()).isIn("false", "0");                         // 둘 다 전공으로 넣었어도
        assertThat(copied.get("professor")).isEqualTo("김교수");
        assertThat(copied.get("room")).isNull();                                               // 서로 다름
        assertThat(copied.get("credit").toString()).isEqualTo("2.5");
        assertThat(copied.get("color_index")).isEqualTo(3);                                    // 내 색 다음 번호 (네트워크가 2)
        assertThat(copied.get("source")).isEqualTo("CATALOG");
    }

    @Test
    void 학점을_몰라_3학점으로_넣은_과목은_이름을_따로_알려줌() throws Exception {
        Member a = detailOwner("김교수", "101", 2.0);
        detailOwner("김교수", "101", 2.5);                                                      // 자료구조 학점만 서로 다름
        Member me = student();
        Res r = merge(me, hash(a));
        assertThat(r.body().get("creditUnknown").toString()).isEqualTo("[\"자료구조\"]");
        assertThat(saved(me, "자료구조").get("credit").toString()).isEqualTo("3.0");

        Member has = student();
        addAll(has, List.of(course("자료구조", null, 5, "09:00", "10:00")));
        r = merge(has, hash(a));
        assertThat(r.body().get("skipped")).hasSize(1);
        assertThat(r.body().get("creditUnknown")).isEmpty();                                   // 건너뛴 과목은 안 알림

        r = call(post(path() + "/catalog/timetables/" + hash(a) + "/import"), has, Map.of("mode", "REPLACE", "expectedCourses", 3, "expectedGrades", 0));
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body().get("creditUnknown").toString()).isEqualTo("[\"자료구조\"]");
    }

    @Test
    void 합쳐서_30과목을_넘으면_하나도_안_넣음() throws Exception {
        Member owner = sharing("가");
        Member me = student();
        List<Map<String, Object>> many = new ArrayList<>();
        for (int i = 0; i < 28; i++) many.add(course("과목" + i, null, 0, "", ""));
        addAll(me, many);
        assertThat(merge(me, hash(owner)).status()).isEqualTo(400);
        assertThat(call(get(path()), me, null).body().get("courses")).hasSize(28);
        Long one = call(get(path()), me, null).body().get("courses").get(0).get("courseId").asLong();
        assertThat(call(delete("/timetables/courses/" + one), me, null).status()).isEqualTo(204);
        assertThat(merge(me, hash(owner)).body().get("timetable").get("courses")).hasSize(30);                // 딱 30은 됨
    }

    @Test
    void 덮어쓰기는_미리_알려준_수만큼_지우고_수가_바뀌었으면_409() throws Exception {
        Member owner = sharing("가");
        String key = hash(owner);
        Member me = student();
        addAll(me, List.of(course("A", null, 4, "09:00", "10:00"), course("B", null, 5, "09:00", "10:00")));
        JsonNode mine = call(get(path()), me, null).body().get("courses");
        call(put("/timetables/courses/" + mine.get(0).get("courseId").asLong() + "/grade"), me, Map.of("grade", "B+"));

        JsonNode notice = preview(me, key).body().get("replace");
        assertThat(notice.get("courses").asInt()).isEqualTo(2);
        assertThat(notice.get("grades").asInt()).isEqualTo(1);
        assertThat(call(post(path() + "/catalog/timetables/" + key + "/import"), me, Map.of("mode", "REPLACE")).status()).isEqualTo(400);     // 확인 없이 덮어쓰기
        assertThat(call(post(path() + "/catalog/timetables/" + key + "/import"), me, Map.of()).status()).isEqualTo(400);

        call(put("/timetables/courses/" + mine.get(1).get("courseId").asLong() + "/grade"), me, Map.of("grade", "A0"));           // 그 사이 성적이 늘어남
        assertThat(replace(me, key, 2, 1).status()).isEqualTo(409);
        assertThat(call(get(path()), me, null).body().get("courses")).hasSize(2);

        notice = preview(me, key).body().get("replace");
        Res r = replace(me, key, notice.get("courses").asInt(), notice.get("grades").asInt());
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body().get("removedCourses").asInt()).isEqualTo(notice.get("courses").asInt()).isEqualTo(2);
        assertThat(r.body().get("removedGrades").asInt()).isEqualTo(notice.get("grades").asInt()).isEqualTo(2);
        assertThat(r.body().get("added").asInt()).isEqualTo(3);
        assertThat(jdbcTemplate.queryForList("SELECT c.name FROM timetable_course c JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id WHERE s.member_no = ?", String.class, me.getMemberNo()))
                .containsExactlyInAnyOrder("가자료구조", "가운영체제", "가네트워크");
    }

    @Test
    void 가져와도_묶음은_하나이고_두_번은_409_주인이_지워도_내_것은_남음() throws Exception {
        Member owner = sharing("가");
        String key = hash(owner);
        Member me = student();
        setting(me, true);
        assertThat(merge(me, key).status()).isEqualTo(200);
        assertThat(hash(me)).isEqualTo(key);
        assertThat(list(me)).hasSize(1);
        assertThat(list(me).get(0).get("mine").asBoolean()).isTrue();
        assertThat(merge(me, key).status()).isEqualTo(409);
        assertThat(replace(me, key, 3, 0).status()).isEqualTo(409);

        assertThat(call(delete(path()), owner, null).status()).isEqualTo(204);
        assertThat(list(me)).isEmpty();                                                        // 나 말고 1명
        assertThat(merge(me, key).status()).isEqualTo(404);
        assertThat(call(get(path()), me, null).body().get("courses")).hasSize(3);
        Member newcomer = student();
        assertThat(list(newcomer)).hasSize(1);                                                  // 가져간 나도 1명으로 셈
    }

    // ── 동시 요청 ──

    private String expectedHash(Member m) throws Exception {
        List<TimetableShareHash.Course> courses = new ArrayList<>();
        for (JsonNode c : call(get(path()), m, null).body().get("courses")) {
            List<TimetableShareHash.Slot> slots = new ArrayList<>();
            c.get("times").forEach(t -> slots.add(new TimetableShareHash.Slot(t.get("dayOfWeek").asInt(), LocalTime.parse(t.get("startTime").asText()), LocalTime.parse(t.get("endTime").asText()))));
            courses.add(new TimetableShareHash.Course(c.get("name").asText(), slots));
        }
        return TimetableShareHash.of(courses);
    }

    private List<Integer> together(List<Callable<Res>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Res>> futures = new ArrayList<>();
        for (Callable<Res> t : tasks) futures.add(pool.submit(() -> { go.await(); return t.call(); }));
        go.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
        List<Integer> result = new ArrayList<>();
        for (Future<Res> f : futures) result.add(f.get().status());
        return result;
    }

    @RepeatedTest(10)
    void 가져오기_두_번과_과목_추가_수정이_동시에_와도_해시가_맞고_두_번_들어가지_않음() throws Exception {
        String key = hash(sharing("가"));
        Member me = student();
        addAll(me, List.of(course("내 과목", null, 4, "09:00", "10:00")));
        setting(me, true);
        long id = call(get(path()), me, null).body().get("courses").get(0).get("courseId").asLong();
        List<Integer> r = together(List.of(() -> merge(me, key), () -> merge(me, key),
                () -> call(post(path() + "/courses"), me, course("동시", null, 5, "09:00", "10:00")),
                () -> call(put("/timetables/courses/" + id), me, course("내 과목 수정", "201", 4, "13:00", "14:00"))));
        assertThat(r).allMatch(s -> s == 200 || s == 201);
        JsonNode courses = call(get(path()), me, null).body().get("courses");
        assertThat(courses.findValuesAsText("name")).containsExactlyInAnyOrder("가자료구조", "가운영체제", "가네트워크", "동시", "내 과목 수정");
        assertThat(hash(me)).isEqualTo(expectedHash(me));
    }

    @RepeatedTest(10)
    void 덮어쓰기와_성적_저장이_동시에_와도_알려주지_않은_성적은_안_지워짐() throws Exception {
        String key = hash(sharing("가"));
        Member me = student();
        addAll(me, List.of(course("내 과목", null, 4, "09:00", "10:00")));
        long id = call(get(path()), me, null).body().get("courses").get(0).get("courseId").asLong();
        List<Integer> r = together(List.of(() -> replace(me, key, 1, 0), () -> call(put("/timetables/courses/" + id + "/grade"), me, Map.of("grade", "A+"))));
        Integer graded = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_course WHERE timetable_course_id = ? AND grade = 'A+'", Integer.class, id);
        if (r.get(1) == 200) assertThat(r.get(0)).isEqualTo(409);                          // 성적이 저장됐으면 덮어쓰기는 멈춤
        assertThat(graded).isEqualTo(r.get(1) == 200 ? 1 : 0);
    }
}
