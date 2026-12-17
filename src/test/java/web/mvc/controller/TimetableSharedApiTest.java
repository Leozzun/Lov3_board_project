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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import web.mvc.domain.Member;
import web.mvc.dto.timetable.ImportReqDto;
import web.mvc.exception.TimetableException;
import web.mvc.repository.MemberRepository;
import web.mvc.service.RetentionService;
import web.mvc.service.TimetableSharedService;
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

// U4-6 3단계: 공유 시간표 목록·미리보기·가져오기 (응답 필드 고정, 범위 밖은 같은 404, 합치기·덮어쓰기)
@SpringBootTest
@AutoConfigureMockMvc
class TimetableSharedApiTest {

    private static final String DEPT = "공유목록시험과";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MemberRepository memberRepository;
    @Autowired private TimetableSharedService sharedService;
    @Autowired private RetentionService retentionService;
    @Autowired private PasswordEncoder passwordEncoder;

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
        for (String dept : List.of(DEPT, "공유목록다른과")) {
            jdbcTemplate.update("DELETE FROM timetable_share_report WHERE department_key = ?", DepartmentKey.of(dept));
            jdbcTemplate.update("DELETE FROM timetable_share_hidden WHERE department_key = ?", DepartmentKey.of(dept));
        }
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

    private void share(Member m, boolean on) throws Exception {
        assertThat(call(put("/timetables/share"), m, Map.of("shared", on)).status()).isEqualTo(200);
    }

    private Member sharing(String prefix) throws Exception {
        Member m = student();
        addAll(m, three(prefix));
        share(m, true);
        return m;
    }

    private JsonNode list(Member m) throws Exception {
        Res r = call(get(path() + "/shared"), m, null);
        assertThat(r.status()).isEqualTo(200);
        return r.body().get("timetables");
    }

    private String hash(Member m) {
        return jdbcTemplate.queryForObject("SELECT share_hash FROM timetable_semester WHERE member_no = ? AND year = ? AND term = ?", String.class, m.getMemberNo(), now.year(), now.term());
    }

    private Res preview(Member m, String key) throws Exception {
        return call(get(path() + "/shared/" + key), m, null);
    }

    private Res merge(Member m, String key) throws Exception {
        return call(post(path() + "/shared/" + key + "/import"), m, Map.of("mode", "MERGE"));
    }

    private Res replace(Member m, String key, int courses, int grades) throws Exception {
        return call(post(path() + "/shared/" + key + "/import"), m, Map.of("mode", "REPLACE", "expectedCourses", courses, "expectedGrades", grades));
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
            input.add(new TimetableShareHash.Course((String) c.get("name"), (String) c.get("room"),
                    List.of(new TimetableShareHash.Slot((Integer) t.get("dayOfWeek"), LocalTime.of(9, 0), LocalTime.of(10, 0)))));
        }
        String hash = TimetableShareHash.of(input);
        jdbcTemplate.update("INSERT INTO timetable_semester (member_no, year, term, reg_date, share_school_id, share_department, share_department_key, share_hash, share_title) "
                + "VALUES (NULL, ?, ?, NOW(6), ?, ?, ?, ?, ?)", now.year(), now.term(), schoolId, DEPT, DepartmentKey.of(DEPT), hash, title);
        Long id = jdbcTemplate.queryForObject("SELECT timetable_semester_id FROM timetable_semester WHERE member_no IS NULL AND share_department_key = ? AND share_title = ?", Long.class, DepartmentKey.of(DEPT), title);
        for (TimetableShareHash.Course c : input) {
            jdbcTemplate.update("INSERT INTO timetable_course (timetable_semester_id, name, room, professor, credit, major, exclude_from_gpa, color_index, source, reg_date, mod_date) VALUES (?, ?, ?, ?, 3.0, 0, 0, 0, 'MANUAL', NOW(6), NOW(6))", id, c.name(), c.room(), professor);
            jdbcTemplate.update("INSERT INTO timetable_course_time (timetable_course_id, day_of_week, start_time, end_time) SELECT MAX(timetable_course_id), ?, '09:00', '10:00' FROM timetable_course WHERE timetable_semester_id = ?", c.times().get(0).dayOfWeek(), id);
        }
        return hash;
    }

    // ── 목록 ──

    @Test
    void 사용자_많은_순_이름순이고_관리자_등록분은_사용자에_안_들어감() throws Exception {
        Member me = student();
        sharing("나");
        sharing("가");
        sharing("다");
        sharing("다");
        String admin = adminTimetable(me.getSchool().getSchoolId(), "1학년 A반", "가", "학과교수");       // "가"와 같은 시간표
        adminTimetable(me.getSchool().getSchoolId(), "1학년 B반", "라", "학과교수");                     // 관리자 것만 있는 시간표

        JsonNode list = list(me);
        assertThat(list.findValuesAsText("users")).containsExactly("2", "1", "1", "0");
        assertThat(list.get(0).get("courseNames").get(0).asText()).startsWith("다");
        assertThat(list.get(1).get("courseNames").get(0).asText()).startsWith("가");
        assertThat(list.get(2).get("courseNames").get(0).asText()).startsWith("나");
        assertThat(list.findValuesAsText("official")).containsExactly("false", "true", "false", "true");
        assertThat(list.get(1).get("key").asText()).isEqualTo(admin);
        assertThat(list.get(1).get("titles").get(0).asText()).isEqualTo("1학년 A반");
        assertThat(list.get(0).get("titles")).isEmpty();
        assertThat(list.get(0).get("credits").decimalValue()).isEqualByComparingTo("9");

        JsonNode p = preview(me, admin).body();
        assertThat(p.get("users").asInt()).isEqualTo(1);
        assertThat(p.get("courses").get(0).get("professor").asText()).isEqualTo("학과교수");                // 관리자 등록분 내용이 우선
    }

    @Test
    void 응답_필드는_정해진_것만_회원_번호_학기_번호_시각_없음() throws Exception {
        Member owner = sharing("가");
        Member me = student();
        Res list = call(get(path() + "/shared"), me, null);
        assertThat(fields(list.body())).containsExactlyInAnyOrder("department", "timetables");
        assertThat(fields(list.body().get("timetables").get(0))).containsExactlyInAnyOrder("key", "users", "official", "titles", "mine", "credits", "courseNames");

        JsonNode p = preview(me, hash(owner)).body();
        assertThat(fields(p)).containsExactlyInAnyOrder("key", "users", "official", "titles", "mine", "credits", "courses", "replace");
        assertThat(fields(p.get("courses").get(0))).containsExactlyInAnyOrder("name", "professor", "room", "credit", "major", "times");
        assertThat(fields(p.get("courses").get(0).get("times").get(0))).containsExactlyInAnyOrder("dayOfWeek", "startTime", "endTime");
        assertThat(fields(p.get("replace"))).containsExactlyInAnyOrder("courses", "grades");
        for (JsonNode body : List.of(list.body(), p)) {
            assertThat(body.toString()).doesNotContainIgnoringCase("member", "semester", "date", "grade\"", "courseId", owner.getName(), owner.getId());
        }
    }

    @Test
    void 학과가_없으면_빈_목록과_null_지난_학기_목록은_404() throws Exception {
        sharing("가");
        Member me = student();
        assertThat(call(put("/members/my"), me, Map.of("department", "")).status()).isEqualTo(200);
        Res r = call(get(path() + "/shared"), me, null);
        assertThat(r.body().get("department").isNull()).isTrue();
        assertThat(r.body().get("timetables")).isEmpty();
        assertThat(call(get("/timetables/" + (now.year() - 1) + "/SPRING/shared"), me, null).status()).isEqualTo(404);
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
            Res r = call(get("/timetables/" + p + "/shared/" + key), me, null);
            assertThat(r.status()).isEqualTo(404);
            assertThat(r.body().get("message").asText()).isEqualTo(message);
            assertThat(call(post("/timetables/" + p + "/shared/" + key + "/import"), me, Map.of("mode", "MERGE")).status()).isEqualTo(404);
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
            for (ThrowingCallable c : List.<ThrowingCallable>of(() -> sharedService.getPreview(m.getMemberNo(), now.year(), now.term(), key),
                    () -> sharedService.importTo(m.getMemberNo(), now.year(), now.term(), key, merge),
                    () -> sharedService.getList(m.getMemberNo(), now.year(), now.term()))) {
                assertThatThrownBy(c::call).isInstanceOfSatisfying(TimetableException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
            }
        }
    }

    private interface ThrowingCallable {
        void call() throws Throwable;
    }

    @Test
    void 숨겼거나_공유를_끈_시간표는_목록에_없고_key도_404() throws Exception {
        Member owner = sharing("가");
        String key = hash(owner);
        Member me = student();
        String message = preview(me, "0".repeat(64)).body().get("message").asText();
        jdbcTemplate.update("INSERT INTO timetable_share_hidden (school_id, year, term, department_key, share_hash, reason, hidden_date) "
                + "SELECT share_school_id, year, term, share_department_key, share_hash, 'ADMIN', NOW(6) FROM timetable_semester WHERE member_no = ?", owner.getMemberNo());
        assertThat(list(me)).isEmpty();
        assertSame404(me, key, message);
        jdbcTemplate.update("DELETE FROM timetable_share_hidden WHERE share_hash = ?", key);
        assertThat(list(me)).hasSize(1);
        share(owner, false);
        assertThat(list(me)).isEmpty();
        assertSame404(me, key, message);
    }

    // ── 가져오기 ──

    @Test
    void 합치기는_같은_이름을_건너뛰고_겹침을_알려주고_성적은_안_가져옴() throws Exception {
        Member owner = student();
        Map<String, Object> full = course("자료구조", "101", 1, "09:00", "10:00");
        full.put("professor", "김교수");
        full.put("credit", 2.5);
        full.put("major", true);
        full.put("colorIndex", 7);
        addAll(owner, List.of(full, course("운영체제", "102", 2, "09:00", "10:00"), course("네트워크", "103", 3, "09:00", "10:00")));
        share(owner, true);
        Long graded = jdbcTemplate.queryForObject("SELECT c.timetable_course_id FROM timetable_course c JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id WHERE s.member_no = ? AND c.name = '자료구조'", Long.class, owner.getMemberNo());
        assertThat(call(put("/timetables/courses/" + graded + "/grade"), owner, Map.of("grade", "A+", "excludeFromGpa", true)).status()).isEqualTo(200);

        Member me = student();
        addAll(me, List.of(course("운영 체제", null, 5, "09:00", "10:00"), course("영어", null, 1, "09:30", "11:00")));
        Res r = merge(me, hash(owner));
        assertThat(r.status()).isEqualTo(200);
        assertThat(fields(r.body())).containsExactlyInAnyOrder("added", "skipped", "removedCourses", "removedGrades", "overlaps", "timetable");
        assertThat(r.body().get("added").asInt()).isEqualTo(2);
        assertThat(r.body().get("skipped")).hasSize(1);
        assertThat(r.body().get("skipped").get(0).asText()).isEqualTo("운영체제");
        assertThat(r.body().get("overlaps")).hasSize(1);
        assertThat(r.body().get("overlaps").get(0).get("course").asText()).isEqualTo("자료구조");
        assertThat(r.body().get("overlaps").get(0).get("existing").asText()).isEqualTo("영어");
        assertThat(r.body().get("removedCourses").asInt()).isZero();
        assertThat(r.body().get("timetable").get("courses")).hasSize(4);

        Map<String, Object> copied = jdbcTemplate.queryForMap("SELECT c.* FROM timetable_course c JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id WHERE s.member_no = ? AND c.name = '자료구조'", me.getMemberNo());
        assertThat(copied.get("grade")).isNull();
        assertThat(copied.get("exclude_from_gpa").toString()).isIn("false", "0");
        assertThat(copied.get("professor")).isEqualTo("김교수");
        assertThat(copied.get("credit").toString()).isEqualTo("2.5");
        assertThat(copied.get("major").toString()).isIn("true", "1");
        assertThat(copied.get("color_index")).isEqualTo(2);                                // 내 색 다음 번호
        assertThat(copied.get("source")).isEqualTo("SHARED");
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
        assertThat(call(post(path() + "/shared/" + key + "/import"), me, Map.of("mode", "REPLACE")).status()).isEqualTo(400);     // 확인 없이 덮어쓰기
        assertThat(call(post(path() + "/shared/" + key + "/import"), me, Map.of()).status()).isEqualTo(400);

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
    void 공유가_켜져_있으면_같은_묶음에_들어가_N이_1만_늘고_주인이_끄면_내_것은_남음() throws Exception {
        Member owner = sharing("가");
        String key = hash(owner);
        Member off = student();
        assertThat(replace(off, key, 0, 0).status()).isEqualTo(200);                      // 공유를 안 켠 사람은 N에 영향 없음
        assertThat(list(off).get(0).get("users").asInt()).isEqualTo(1);
        assertThat(list(off).get(0).get("mine").asBoolean()).isTrue();

        Member me = student();
        share(me, true);
        assertThat(merge(me, key).status()).isEqualTo(200);
        assertThat(hash(me)).isEqualTo(key);
        assertThat(list(me)).hasSize(1);
        assertThat(list(me).get(0).get("users").asInt()).isEqualTo(2);
        assertThat(merge(me, key).status()).isEqualTo(409);                                // 다시 가져와도 늘지 않음
        assertThat(replace(me, key, 3, 0).status()).isEqualTo(409);
        assertThat(list(me).get(0).get("users").asInt()).isEqualTo(2);

        assertThat(call(delete(path()), owner, null).status()).isEqualTo(204);
        assertThat(list(me).get(0).get("users").asInt()).isEqualTo(1);
        assertThat(call(get(path()), me, null).body().get("courses")).hasSize(3);
    }

    // ── 신고·숨김 ──

    private Res report(Member m, String key) throws Exception {
        return call(post(path() + "/shared/" + key + "/report"), m, null);
    }

    private void reportBy(int count, String key) throws Exception {
        for (int i = 0; i < count; i++) assertThat(report(student(), key).status()).isEqualTo(204);
    }

    private JsonNode myShare(Member m) throws Exception {
        return call(get("/timetables/share"), m, null).body().get("semesters").get(0);
    }

    private Long hiddenId(String key) {
        return jdbcTemplate.queryForObject("SELECT timetable_share_hidden_id FROM timetable_share_hidden WHERE share_hash = ? AND department_key = ?", Long.class, key, DepartmentKey.of(DEPT));
    }

    private int count(String sql, Object... args) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + sql, Integer.class, args);
    }

    @Test
    void 세_명이_신고하면_묶음_전체가_숨겨지고_같은_내용을_새로_올려도_숨김() throws Exception {
        Member owner = sharing("가");
        Member user = sharing("가");
        Member other = sharing("나");
        String key = hash(owner);
        Member viewer = student();
        String message = preview(viewer, "0".repeat(64)).body().get("message").asText();

        Member first = student();
        assertThat(report(first, key).status()).isEqualTo(204);
        assertThat(report(first, key).status()).isEqualTo(409);                            // 같은 회원은 한 번만
        assertThat(report(user, key).status()).isEqualTo(400);                             // 내가 쓰는 시간표
        Member privateUser = student();
        addAll(privateUser, three("가"));                                                   // 공유를 안 켰어도 내용이 같으면 내 것
        assertThat(report(privateUser, key).status()).isEqualTo(400);
        reportBy(1, key);
        assertThat(list(viewer)).hasSize(2);
        assertThat(myShare(owner).get("listed").asBoolean()).isTrue();
        reportBy(1, key);                                                                   // 3번째

        assertThat(list(viewer)).hasSize(1);
        assertThat(list(viewer).get(0).get("key").asText()).isEqualTo(hash(other));
        assertSame404(viewer, key, message);
        assertThat(report(viewer, key).status()).isEqualTo(404);
        assertThat(report(first, key).status()).isEqualTo(404);

        for (Member m : List.of(owner, user)) {                                             // 같이 숨겨진 사람에게 이유만
            JsonNode s = myShare(m);
            assertThat(fields(s)).containsExactlyInAnyOrder("year", "term", "listed", "reason", "hiddenBy");
            assertThat(s.get("listed").asBoolean()).isFalse();
            assertThat(s.get("reason").asText()).isEqualTo("HIDDEN");
            assertThat(s.get("hiddenBy").asText()).isEqualTo("REPORT");
        }
        assertThat(myShare(other).get("hiddenBy").isNull()).isTrue();
        assertThat(call(get(path()), owner, null).body().get("courses")).hasSize(3);      // 내 시간표는 그대로 씀

        addAll(owner, List.of(course("한 과목 추가", null, 5, "09:00", "10:00")));             // 고쳐도 숨김
        assertThat(list(viewer)).hasSize(1);
        assertThat(myShare(owner).get("reason").asText()).isEqualTo("HIDDEN");
        assertThat(call(delete(path()), user, null).status()).isEqualTo(204);               // 지웠다가 똑같이 다시 만들어도 숨김
        addAll(user, three("가"));
        Member fresh = sharing("가");
        assertThat(list(viewer)).hasSize(1);
        assertThat(myShare(user).get("hiddenBy").asText()).isEqualTo("REPORT");
        assertThat(myShare(fresh).get("hiddenBy").asText()).isEqualTo("REPORT");
    }

    @Test
    void 숨김을_해제하면_고친_사람까지_풀리고_새_신고가_다시_3건이어야_숨김() throws Exception {
        Member owner = sharing("가");
        Member edited = sharing("가");
        String key = hash(owner);
        List<Member> reporters = List.of(student(), student(), student());
        for (Member r : reporters) assertThat(report(r, key).status()).isEqualTo(204);
        addAll(edited, List.of(course("추가", null, 5, "09:00", "10:00")));
        Member viewer = student();
        assertThat(list(viewer)).isEmpty();

        sharedService.unhide(hiddenId(key));
        assertThat(count("timetable_share_hidden WHERE share_hash = ?", key)).isZero();
        assertThat(count("timetable_semester WHERE share_hidden_id IS NOT NULL AND member_no IN (?, ?)", owner.getMemberNo(), edited.getMemberNo())).isZero();
        assertThat(count("timetable_share_report WHERE share_hash = ? AND status = 'PENDING'", key)).isZero();
        assertThat(count("timetable_share_report WHERE share_hash = ? AND status = 'HANDLED'", key)).isEqualTo(3);
        assertThat(list(viewer)).hasSize(2);
        assertThat(myShare(edited).get("listed").asBoolean()).isTrue();

        assertThat(report(reporters.get(0), key).status()).isEqualTo(409);                 // 예전에 신고한 사람이 다시 쌓을 수 없음
        reportBy(2, key);
        assertThat(preview(viewer, key).status()).isEqualTo(200);                           // 새 신고 2건
        reportBy(1, key);
        assertThat(preview(viewer, key).status()).isEqualTo(404);
        Long id = hiddenId(key);
        sharedService.unhide(id);
        assertThatThrownBy(() -> sharedService.unhide(id)).isInstanceOfSatisfying(TimetableException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void 신고도_범위_밖이면_같은_404이고_다른_학과의_같은_내용은_안_숨겨짐() throws Exception {
        Member owner = sharing("가");
        String key = hash(owner);
        Member me = student();
        String message = preview(me, "0".repeat(64)).body().get("message").asText();
        Member otherDept = student();
        otherDept.setDepartment("공유목록다른과");
        memberRepository.save(otherDept);
        addAll(otherDept, three("가"));
        share(otherDept, true);
        for (Res r : List.of(report(me, "0".repeat(64)), report(me, "x"), call(post("/timetables/" + (now.year() + 1) + "/" + now.term() + "/shared/" + key + "/report"), me, null))) {
            assertThat(r.status()).isEqualTo(404);
            assertThat(r.body().get("message").asText()).isEqualTo(message);
        }
        Member stranger = student();
        stranger.setDepartment("아무과");
        memberRepository.save(stranger);
        assertThat(report(stranger, key).status()).isEqualTo(404);
        Member suspended = student();
        suspended.setStatus(Member.STATUS_SUSPENDED);
        memberRepository.save(suspended);
        for (Member m : List.of(suspended, testMembers.createUnverified())) {
            assertThatThrownBy(() -> sharedService.report(m.getMemberNo(), now.year(), now.term(), key))
                    .isInstanceOfSatisfying(TimetableException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        }
        reportBy(3, key);
        assertThat(list(me)).isEmpty();
        assertThat(list(otherDept)).hasSize(1);                                             // 해시는 같아도 학과가 다른 묶음
    }

    @Test
    void 관리자_등록분이_있는_묶음은_신고가_쌓여도_안_숨김() throws Exception {
        Member me = student();
        String key = adminTimetable(me.getSchool().getSchoolId(), "1학년 A반", "가", "학과교수");
        reportBy(3, key);
        assertThat(list(me)).hasSize(1);
        assertThat(count("timetable_share_report WHERE share_hash = ? AND status = 'PENDING'", key)).isEqualTo(3);
    }

    @Test
    void 신고한_회원이_탈퇴하면_그_신고만_삭제() throws Exception {
        String key = hash(sharing("가"));
        Member leaver = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        leaver.setDepartment(DEPT);
        memberRepository.save(leaver);
        assertThat(report(leaver, key).status()).isEqualTo(204);
        reportBy(1, key);
        assertThat(call(post("/members/my/withdraw"), leaver, Map.of("pwd", "abcd1234")).status()).isEqualTo(204);
        assertThat(count("timetable_share_report WHERE share_hash = ?", key)).isEqualTo(1);
        reportBy(1, key);                                                                   // 남은 신고 2건
        assertThat(preview(student(), key).status()).isEqualTo(200);
    }

    @Test
    void 일년_지난_신고와_숨김_기록을_지우면_행의_숨김도_풀림() throws Exception {
        Member owner = sharing("가");
        String key = hash(owner);
        reportBy(3, key);
        retentionService.purgeOldTimetableShareReports();
        retentionService.purgeOldTimetableShareHidden();
        assertThat(count("timetable_share_report WHERE share_hash = ?", key)).isEqualTo(3);
        assertThat(count("timetable_share_hidden WHERE share_hash = ?", key)).isEqualTo(1);

        jdbcTemplate.update("UPDATE timetable_share_report SET reg_date = NOW(6) - INTERVAL 367 DAY WHERE share_hash = ?", key);
        jdbcTemplate.update("UPDATE timetable_share_hidden SET hidden_date = NOW(6) - INTERVAL 367 DAY WHERE share_hash = ?", key);
        assertThat(retentionService.purgeOldTimetableShareReports()).isGreaterThanOrEqualTo(3);
        assertThat(retentionService.purgeOldTimetableShareHidden()).isGreaterThanOrEqualTo(1);
        assertThat(count("timetable_share_report WHERE share_hash = ?", key)).isZero();
        assertThat(count("timetable_semester WHERE member_no = ? AND share_hidden_id IS NULL", owner.getMemberNo())).isEqualTo(1);
    }

    @RepeatedTest(10)
    void 세_명이_동시에_신고해도_빠짐없이_세어_숨김() throws Exception {
        String key = hash(sharing("가"));
        List<Callable<Res>> tasks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Member m = student();
            tasks.add(() -> report(m, key));
        }
        assertThat(together(tasks)).containsOnly(204);
        assertThat(count("timetable_share_hidden WHERE share_hash = ?", key)).isEqualTo(1);
        assertThat(preview(student(), key).status()).isEqualTo(404);
    }

    // ── 동시 요청 ──

    private String expectedHash(Member m) throws Exception {
        List<TimetableShareHash.Course> courses = new ArrayList<>();
        for (JsonNode c : call(get(path()), m, null).body().get("courses")) {
            List<TimetableShareHash.Slot> slots = new ArrayList<>();
            c.get("times").forEach(t -> slots.add(new TimetableShareHash.Slot(t.get("dayOfWeek").asInt(), LocalTime.parse(t.get("startTime").asText()), LocalTime.parse(t.get("endTime").asText()))));
            courses.add(new TimetableShareHash.Course(c.get("name").asText(), c.get("room").isNull() ? null : c.get("room").asText(), slots));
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
        share(me, true);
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
