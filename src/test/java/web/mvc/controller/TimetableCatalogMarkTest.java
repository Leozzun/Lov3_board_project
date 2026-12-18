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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import web.mvc.domain.Member;
import web.mvc.dto.timetable.BundleRow;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.TimetableSemesterRepository;
import web.mvc.service.RetentionService;
import web.mvc.service.TimetableCatalogService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U4-6: 안내를 본 회원만 세고, 쓰지 않기·과목·학과·학교·상태 변경과 탈퇴가 목록 대상(findBundleRows)에 바로 반영되는지, 비교값 규칙이 바뀌면 다시 계산하는지 (V46)
@SpringBootTest
@AutoConfigureMockMvc
class TimetableCatalogMarkTest {

    private static final String DEPT = "공유시험학과";
    private static final String OTHER_DEPT = "공유시험둘째학과";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private MemberRepository memberRepository;
    @Autowired private TimetableSemesterRepository semesterRepository;
    @Autowired private RetentionService retentionService;
    @Autowired private TimetableCatalogService catalogService;
    @Autowired private web.mvc.service.AdminDepartmentService adminDepartmentService;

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
        jdbcTemplate.update("DELETE FROM school_department_alias WHERE alias_key IN (?, ?)", DepartmentKey.of(DEPT), DepartmentKey.of(OTHER_DEPT));
        jdbcTemplate.update("DELETE FROM school_department WHERE name_key IN (?, ?)", DepartmentKey.of(DEPT), DepartmentKey.of(OTHER_DEPT));
        members.clear();
        testMembers.cleanUp();
    }

    private Member student() {
        Member m = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        m.setDepartment(DEPT);
        members.add(m.getMemberNo());
        return memberRepository.save(m);
    }

    private ResultActions json(MockHttpServletRequestBuilder b, Member m, Object body) throws Exception {
        return mockMvc.perform(b.header("Authorization", testMembers.bearer(m)).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private JsonNode body(ResultActions r) throws Exception {
        return objectMapper.readTree(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static Map<String, Object> course(String name, String room, int day, String start, String end) {
        Map<String, Object> c = new HashMap<>();
        c.put("name", name);
        c.put("room", room);
        c.put("times", day == 0 ? List.of() : List.of(Map.of("dayOfWeek", day, "startTime", start, "endTime", end)));
        return c;
    }

    private String path() {
        return "/timetables/" + now.year() + "/" + now.term();
    }

    private long add(Member m, Map<String, Object> course) throws Exception {
        return body(json(post(path() + "/courses"), m, course).andExpect(status().isCreated())).get("courseId").asLong();
    }

    // 시간 있는 과목 3개
    private List<Long> addThree(Member m) throws Exception {
        return List.of(add(m, course("자료구조", "101", 1, "09:00", "10:00")), add(m, course("운영체제", "102", 2, "09:00", "10:00")),
                add(m, course("네트워크", "103", 3, "09:00", "10:00")));
    }

    // 안내를 봤음(counted) / 쓰지 않기
    private void setting(Member m, boolean counted) throws Exception {
        json(post("/timetables/catalog/notice"), m, Map.of()).andExpect(status().isOk());
        json(put("/timetables/catalog/setting"), m, Map.of("excluded", !counted)).andExpect(status().isOk());
    }

    private Member sharing() throws Exception {
        Member m = student();
        addThree(m);
        setting(m, true);
        return m;
    }

    // 목록이 세는 행 (아무도 빼지 않고)
    private List<BundleRow> rows(Long schoolId, String department) {
        List<String> keys = jdbcTemplate.queryForList("SELECT DISTINCT share_hash FROM timetable_semester WHERE share_hash IS NOT NULL AND share_school_id = ?", String.class, schoolId);
        return keys.isEmpty() ? List.of() : semesterRepository.findBundleRows(schoolId, now.year(), now.term(), DepartmentKey.of(department), -1L, keys);
    }

    private Set<String> groups(Member m, String department) {
        Set<String> keys = new HashSet<>();
        rows(m.getSchool().getSchoolId(), department).forEach(x -> keys.add(x.key()));
        return keys;
    }

    private long users(Member m, String department) {
        return rows(m.getSchool().getSchoolId(), department).stream().filter(x -> !x.admin()).count();
    }

    private String savedHash(Member m) {
        return jdbcTemplate.queryForObject("SELECT share_hash FROM timetable_semester WHERE member_no = ? AND year = ? AND term = ?", String.class, m.getMemberNo(), now.year(), now.term());
    }

    // DB에 남은 과목으로 다시 계산한 해시
    private String expectedHash(Member m) {
        Map<Long, TimetableShareHash.Course> courses = new LinkedHashMap<>();
        jdbcTemplate.query("SELECT c.timetable_course_id id, c.name, t.day_of_week, t.start_time, t.end_time FROM timetable_course c "
                + "JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id "
                + "LEFT JOIN timetable_course_time t ON t.timetable_course_id = c.timetable_course_id WHERE s.member_no = ? AND s.year = ? AND s.term = ?", rs -> {
            TimetableShareHash.Course c = courses.computeIfAbsent(rs.getLong("id"), k -> {
                try {
                    return new TimetableShareHash.Course(rs.getString("name"), new ArrayList<>());
                } catch (java.sql.SQLException e) {
                    throw new IllegalStateException(e);
                }
            });
            if (rs.getObject("day_of_week") != null) {
                c.times().add(new TimetableShareHash.Slot(rs.getInt("day_of_week"), rs.getObject("start_time", LocalTime.class), rs.getObject("end_time", LocalTime.class)));
            }
        }, m.getMemberNo(), now.year(), now.term());
        return TimetableShareHash.of(new ArrayList<>(courses.values()));
    }

    private List<String> courseKeys(Member m) {
        return jdbcTemplate.queryForList("SELECT c.course_key FROM timetable_course c JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id WHERE s.member_no = ? ORDER BY c.timetable_course_id", String.class, m.getMemberNo());
    }

    private static String courseKey(String name, int day) {
        return TimetableShareHash.courseKey(new TimetableShareHash.Course(name, List.of(new TimetableShareHash.Slot(day, LocalTime.of(9, 0), LocalTime.of(10, 0)))));
    }

    @Test
    void 안내를_보기_전에는_안_세고_보면_세고_쓰지_않기를_켜면_바로_빠짐() throws Exception {
        Member a = student();
        addThree(a);
        assertThat(groups(a, DEPT)).isEmpty();
        assertThat(savedHash(a)).isNull();
        assertThat(courseKeys(a)).containsOnlyNulls();

        setting(a, true);
        assertThat(users(a, DEPT)).isEqualTo(1);
        assertThat(courseKeys(a)).containsExactly(courseKey("자료구조", 1), courseKey("운영체제", 2), courseKey("네트워크", 3));
        Member b = sharing();                                                            // 같은 시간표 → 한 묶음
        assertThat(groups(a, DEPT)).hasSize(1);
        assertThat(users(a, DEPT)).isEqualTo(2);

        setting(a, false);
        assertThat(users(b, DEPT)).isEqualTo(1);
        add(a, course("새 과목", null, 4, "09:00", "10:00"));                              // 과목을 바꿔도 다시 안 셈
        assertThat(savedHash(a)).isNull();
        setting(b, false);
        assertThat(groups(b, DEPT)).isEmpty();
    }

    @Test
    void 안내를_본_뒤에_만든_시간표도_세고_학기를_지우면_빠짐() throws Exception {
        Member a = student();
        setting(a, true);
        addThree(a);
        assertThat(users(a, DEPT)).isEqualTo(1);
        mockMvc.perform(delete(path()).header("Authorization", testMembers.bearer(a))).andExpect(status().isNoContent());
        assertThat(groups(a, DEPT)).isEmpty();
    }

    @Test
    void 강의실이_달라도_같은_묶음이고_과목은_지우면_바로_빠짐() throws Exception {
        Member a = sharing();
        Member b = student();
        setting(b, true);
        add(b, course("자료 구조", "공101", 1, "09:00", "10:00"));
        add(b, course("운영체제", null, 2, "09:00", "10:00"));
        long last = add(b, course("네트워크", "다른 건물", 3, "09:00", "10:00"));
        assertThat(savedHash(b)).isEqualTo(savedHash(a));
        assertThat(groups(a, DEPT)).hasSize(1);
        assertThat(users(a, DEPT)).isEqualTo(2);
        mockMvc.perform(delete("/timetables/courses/" + last).header("Authorization", testMembers.bearer(b))).andExpect(status().isNoContent());
        assertThat(users(a, DEPT)).isEqualTo(1);
    }

    @Test
    void 탈퇴하면_빠지고_설정도_지워짐() throws Exception {
        Member a = sharing();
        Member b = sharing();
        json(post("/members/my/withdraw"), a, Map.of("pwd", "abcd1234")).andExpect(status().isNoContent());
        assertThat(users(b, DEPT)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_catalog_setting WHERE member_no = ?", Integer.class, a.getMemberNo())).isZero();
    }

    @Test
    void 학교를_바꾸면_과목을_안_건드려도_바로_새_학교로_옮겨감() throws Exception {
        Member a = sharing();
        Long oldSchool = a.getSchool().getSchoolId();
        // 다른 학교로 인증한 지 31일 지난 상태에서, 가입 이메일(신구대)로 학교를 바꿈
        Long other = jdbcTemplate.queryForObject("SELECT MIN(school_id) FROM school WHERE school_id <> ?", Long.class, oldSchool);
        jdbcTemplate.update("UPDATE member SET school_id = ?, school_verified_date = NOW(6) - INTERVAL 31 DAY WHERE member_no = ?", other, a.getMemberNo());
        jdbcTemplate.update("UPDATE timetable_semester SET share_school_id = ? WHERE member_no = ?", other, a.getMemberNo());
        assertThat(rows(other, DEPT)).hasSize(1);

        mockMvc.perform(post("/members/my/school/signup-email").header("Authorization", testMembers.bearer(a))).andExpect(status().isOk());

        assertThat(memberRepository.findById(a.getMemberNo()).orElseThrow().getSchool().getSchoolId()).isEqualTo(oldSchool);
        assertThat(rows(other, DEPT)).isEmpty();
        assertThat(users(a, DEPT)).isEqualTo(1);
        assertThat(savedHash(a)).isEqualTo(expectedHash(a));
        assertThat(courseKeys(a)).doesNotContainNull();
    }

    @Test
    void 학과를_바꾸면_새_학과로_옮겨가고_비우면_빠짐() throws Exception {
        Member a = sharing();
        json(put("/members/my"), a, Map.of("department", "공유 시험 둘째학부")).andExpect(status().isOk());    // 적는 방식이 달라도 같은 비교값
        assertThat(groups(a, DEPT)).isEmpty();
        assertThat(users(a, OTHER_DEPT)).isEqualTo(1);

        json(put("/members/my"), a, Map.of("department", "")).andExpect(status().isOk());
        assertThat(groups(a, OTHER_DEPT)).isEmpty();
        assertThat(savedHash(a)).isNull();
        assertThat(courseKeys(a)).doesNotContainNull();                                  // 학교 전체 과목 검색에는 그대로 셈
        assertThat(jdbcTemplate.queryForObject("SELECT share_school_id FROM timetable_semester WHERE member_no = ?", Long.class, a.getMemberNo())).isEqualTo(a.getSchool().getSchoolId());

        json(put("/members/my"), a, Map.of("department", DEPT)).andExpect(status().isOk());
        assertThat(users(a, DEPT)).isEqualTo(1);
        json(put("/members/my"), a, Map.of("headline", "안녕")).andExpect(status().isOk());                 // 다른 항목만 바꾸면 그대로
        assertThat(users(a, DEPT)).isEqualTo(1);
    }

    @Test
    void 정지되면_빠지고_풀리면_다시_나옴() throws Exception {
        Member admin = testMembers.create("ROLE_ADMIN");
        Member a = sharing();
        Member b = sharing();
        json(patch("/admin/members/" + a.getMemberNo()), admin, Map.of("status", "SUSPENDED")).andExpect(status().isOk());
        assertThat(users(b, DEPT)).isEqualTo(1);
        json(patch("/admin/members/" + a.getMemberNo()), admin, Map.of("status", "ACTIVE")).andExpect(status().isOk());
        assertThat(users(b, DEPT)).isEqualTo(2);
    }

    @Test
    void 과목을_추가_수정_삭제할_때마다_해시를_다시_계산() throws Exception {
        Member a = sharing();
        String h1 = savedHash(a);
        assertThat(h1).isEqualTo(expectedHash(a));

        long d = add(a, course("데이터베이스", "104", 4, "09:00", "10:00"));
        String h2 = savedHash(a);
        assertThat(h2).isEqualTo(expectedHash(a)).isNotEqualTo(h1);

        json(put("/timetables/courses/" + d), a, course("데이터베이스", "104", 4, "13:00", "14:00")).andExpect(status().isOk());
        String h3 = savedHash(a);
        assertThat(h3).isEqualTo(expectedHash(a)).isNotEqualTo(h2);

        json(put("/timetables/courses/" + d + "/grade"), a, Map.of("grade", "A+")).andExpect(status().isOk());                     // 성적은 무관
        assertThat(savedHash(a)).isEqualTo(h3);

        mockMvc.perform(delete("/timetables/courses/" + d).header("Authorization", testMembers.bearer(a))).andExpect(status().isNoContent());
        assertThat(savedHash(a)).isEqualTo(h1);

        json(post(path() + "/courses/batch"), a, Map.of("source", "AI_TEXT", "courses", List.of(course("묶음1", null, 5, "09:00", "10:00"), course("묶음2", null, 0, "", ""))))
                .andExpect(status().isCreated());
        assertThat(savedHash(a)).isEqualTo(expectedHash(a)).isNotEqualTo(h1);
    }

    @Test
    void 시간_있는_과목_3개_미만이거나_연락처가_있으면_묶음이_아님() throws Exception {
        Member a = student();
        setting(a, true);
        add(a, course("자료구조", null, 1, "09:00", "10:00"));
        add(a, course("운영체제", null, 2, "09:00", "10:00"));
        add(a, course("온라인 교양", null, 0, "", ""));                                  // 시간 없는 과목은 안 셈
        assertThat(groups(a, DEPT)).isEmpty();
        assertThat(courseKeys(a)).doesNotContainNull();                                  // 과목 하나씩은 셈

        long c = add(a, course("네트워크", null, 3, "09:00", "10:00"));
        assertThat(users(a, DEPT)).isEqualTo(1);

        for (Map<String, Object> bad : List.of(course("연락 010-1234-5678", null, 3, "09:00", "10:00"), course("네트워크", "카톡: abc123", 3, "09:00", "10:00"))) {
            json(put("/timetables/courses/" + c), a, bad).andExpect(status().isOk());     // 내 시간표에는 저장됨
            assertThat(groups(a, DEPT)).isEmpty();
            assertThat(courseKeys(a)).filteredOn(Objects::isNull).hasSize(1);             // 연락처가 있는 과목만 빠짐
        }
        Map<String, Object> professor = course("네트워크", null, 3, "09:00", "10:00");
        professor.put("professor", "a@b.com");
        json(put("/timetables/courses/" + c), a, professor).andExpect(status().isOk());
        assertThat(groups(a, DEPT)).isEmpty();
        json(put("/timetables/courses/" + c), a, course("네트워크", null, 3, "09:00", "10:00")).andExpect(status().isOk());
        assertThat(users(a, DEPT)).isEqualTo(1);

        mockMvc.perform(delete("/timetables/courses/" + c).header("Authorization", testMembers.bearer(a))).andExpect(status().isNoContent());
        assertThat(groups(a, DEPT)).isEmpty();
    }

    @Test
    void 지난_학기는_안_세고_정리해도_관리자_행은_그대로() throws Exception {
        Member a = sharing();
        for (int i = 1; i <= 3; i++) {
            json(post("/timetables/" + (now.year() - 1) + "/SPRING/courses"), a, course("지난 과목" + i, null, i, "09:00", "10:00")).andExpect(status().isCreated());
        }
        String pastHash = "SELECT share_hash FROM timetable_semester WHERE member_no = ? AND year = ?";
        assertThat(jdbcTemplate.queryForObject(pastHash, String.class, a.getMemberNo(), now.year() - 1)).isNull();

        // 학기가 지나기 전에 붙은 표시가 남아 있는 상황 + 지난 학기 관리자 시간표
        Long school = a.getSchool().getSchoolId();
        String key = DepartmentKey.of(DEPT);
        jdbcTemplate.update("UPDATE timetable_semester SET share_school_id = ?, share_department = ?, share_department_key = ?, share_hash = REPEAT('a', 64) WHERE member_no = ? AND year = ?", school, DEPT, key, a.getMemberNo(), now.year() - 1);
        jdbcTemplate.update("INSERT INTO timetable_semester (member_no, year, term, reg_date, share_school_id, share_department, share_department_key, share_hash, share_title) "
                + "VALUES (NULL, ?, 'SPRING', NOW(6), ?, ?, ?, REPEAT('b', 64), 'A반')", now.year() - 1, school, DEPT, key);

        assertThat(retentionService.clearPastTimetableCatalog()).isGreaterThanOrEqualTo(1);

        Map<String, Object> past = jdbcTemplate.queryForMap("SELECT share_school_id, share_department, share_department_key, share_hash FROM timetable_semester WHERE member_no = ? AND year = ?", a.getMemberNo(), now.year() - 1);
        assertThat(past.values()).containsOnlyNulls();
        assertThat(jdbcTemplate.queryForMap("SELECT share_school_id, share_department_key, share_hash, share_title FROM timetable_semester WHERE member_no IS NULL AND share_department_key = ?", key))
                .containsEntry("share_school_id", school).containsEntry("share_hash", "b".repeat(64)).containsEntry("share_title", "A반");
        assertThat(users(a, DEPT)).isEqualTo(1);                                          // 이번 학기는 그대로
        assertThat(retentionService.clearPastTimetableCatalog()).isZero();
    }

    // ── 동시 요청 (실제 스레드, 실제 트랜잭션) ──

    private void together(List<Callable<Integer>> tasks, Integer... allowed) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> t : tasks) futures.add(pool.submit(() -> { go.await(); return t.call(); }));
        go.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();
        for (Future<Integer> f : futures) assertThat(f.get()).isIn((Object[]) allowed);
    }

    private Callable<Integer> call(MockHttpServletRequestBuilder b, Member m, Object body) {
        return () -> json(b, m, body).andReturn().getResponse().getStatus();
    }

    @RepeatedTest(10)
    void 과목_추가_수정_삭제_성적이_동시에_와도_마지막_상태와_해시가_맞음() throws Exception {
        Member a = sharing();
        long x = add(a, course("수정할 과목", null, 4, "09:00", "10:00"));
        long y = add(a, course("지울 과목", null, 5, "09:00", "10:00"));
        together(List.of(
                call(post(path() + "/courses"), a, course("동시1", null, 1, "13:00", "14:00")),
                call(post(path() + "/courses"), a, course("동시2", null, 2, "13:00", "14:00")),
                call(put("/timetables/courses/" + x), a, course("수정함", "201", 4, "15:00", "16:00")),
                call(put("/timetables/courses/" + x + "/grade"), a, Map.of("grade", "A+")),
                call(delete("/timetables/courses/" + y), a, Map.of())), 200, 201, 204);
        assertThat(jdbcTemplate.queryForList("SELECT c.name FROM timetable_course c JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id WHERE s.member_no = ?", String.class, a.getMemberNo()))
                .containsExactlyInAnyOrder("자료구조", "운영체제", "네트워크", "동시1", "동시2", "수정함");
        assertThat(jdbcTemplate.queryForObject("SELECT grade FROM timetable_course WHERE timetable_course_id = ?", String.class, x)).isEqualTo("A+");
        assertThat(savedHash(a)).isNotNull().isEqualTo(expectedHash(a));
    }

    @RepeatedTest(10)
    void 쓰지_않기와_첫_과목_저장이_동시에_와도_끈_뒤에_남지_않음() throws Exception {
        Member a = student();
        setting(a, true);
        List<Map<String, Object>> three = List.of(course("가", null, 1, "09:00", "10:00"), course("나", null, 2, "09:00", "10:00"), course("다", null, 3, "09:00", "10:00"));
        together(List.of(call(post(path() + "/courses/batch"), a, Map.of("source", "MANUAL", "courses", three)),
                () -> { setting(a, false); return 200; }), 200, 201);
        assertThat(savedHash(a)).isNull();
        assertThat(groups(a, DEPT)).isEmpty();
    }

    @RepeatedTest(10)
    void 학과_변경과_과목_추가가_동시에_와도_새_학과와_해시가_맞음() throws Exception {
        Member a = sharing();
        together(List.of(call(put("/members/my"), a, Map.of("department", OTHER_DEPT)),
                call(post(path() + "/courses"), a, course("동시", null, 4, "09:00", "10:00"))), 200, 201);
        assertThat(groups(a, DEPT)).isEmpty();
        assertThat(users(a, OTHER_DEPT)).isEqualTo(1);
        assertThat(savedHash(a)).isEqualTo(expectedHash(a));
    }

    @RepeatedTest(10)
    void 학교_변경과_과목_추가가_동시에_와도_새_학교와_해시가_맞음() throws Exception {
        Member a = sharing();
        Long school = a.getSchool().getSchoolId();
        Long other = jdbcTemplate.queryForObject("SELECT MIN(school_id) FROM school WHERE school_id <> ?", Long.class, school);
        jdbcTemplate.update("UPDATE member SET school_id = ?, school_verified_date = NOW(6) - INTERVAL 31 DAY WHERE member_no = ?", other, a.getMemberNo());
        jdbcTemplate.update("UPDATE timetable_semester SET share_school_id = ? WHERE member_no = ?", other, a.getMemberNo());
        together(List.of(call(post("/members/my/school/signup-email"), a, Map.of()),
                call(post(path() + "/courses"), a, course("동시", null, 4, "09:00", "10:00"))), 200, 201);
        assertThat(rows(other, DEPT)).isEmpty();
        assertThat(users(a, DEPT)).isEqualTo(1);
        assertThat(savedHash(a)).isEqualTo(expectedHash(a));
    }

    // ── 비교값 규칙이 바뀌었을 때 (TimetableShareHash.VERSION) ──

    private void makeOld(Member m, String hash, String courseKey) {
        jdbcTemplate.update("UPDATE timetable_semester SET share_hash = ?, share_key_version = 1 WHERE member_no = ?", hash, m.getMemberNo());
        jdbcTemplate.update("UPDATE timetable_course c JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id SET c.course_key = IF(c.name = '자료구조', ?, REPEAT('e', 64)), c.name_key = NULL WHERE s.member_no = ?", courseKey, m.getMemberNo());
    }

    private void hide(String kind, Member m, String departmentKey, String key, int version) {
        jdbcTemplate.update("INSERT INTO timetable_catalog_hidden (kind, school_id, year, term, department_key, content_key, key_version, summary, hidden_date) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW(6) - INTERVAL 10 DAY)",
                kind, m.getSchool().getSchoolId(), now.year(), now.term(), departmentKey, key, version, DEPT);
    }

    private List<Map<String, Object>> hidden() {
        return jdbcTemplate.queryForList("SELECT kind, content_key, key_version, hidden_date < NOW(6) - INTERVAL 9 DAY AS kept FROM timetable_catalog_hidden WHERE summary = ? ORDER BY kind", DEPT);
    }

    @Test
    void 옛_규칙으로_만든_값은_다시_계산하고_숨긴_것은_새_값으로_옮겨_계속_숨김() throws Exception {
        Member a = sharing();
        Member b = sharing();
        Member excluded = sharing();
        String bundle = savedHash(a);
        String oldHash = "1".repeat(64);
        String oldKey = "2".repeat(64);
        for (Member m : List.of(a, b, excluded)) makeOld(m, oldHash, oldKey);
        jdbcTemplate.update("UPDATE timetable_catalog_setting SET excluded = 1 WHERE member_no = ?", excluded.getMemberNo());
        hide("BUNDLE", a, DepartmentKey.of(DEPT), oldHash, 1);
        hide("COURSE", a, "", oldKey, 1);
        hide("COURSE", a, "", "3".repeat(64), 1);                                          // 지금은 아무도 안 쓰는 내용
        // 관리자 등록분: 묶음 하나, 과목만 모아 둔 행 하나
        Long school = a.getSchool().getSchoolId();
        for (String title : List.of("A반", "과목 목록")) {
            jdbcTemplate.update("INSERT INTO timetable_semester (member_no, year, term, reg_date, share_school_id, share_department, share_department_key, share_title) VALUES (NULL, ?, ?, NOW(6), ?, ?, ?, ?)",
                    now.year(), now.term(), school, DEPT, DepartmentKey.of(DEPT), title);
            jdbcTemplate.update("INSERT INTO timetable_course (timetable_semester_id, name, reg_date, mod_date) SELECT MAX(timetable_semester_id), 'ＡＩ 개론', NOW(6), NOW(6) FROM timetable_semester WHERE share_department = ?", DEPT);
        }

        TimetableCatalogService.RecalculateResult result = catalogService.recalculateOldKeys();
        assertThat(result.failed()).isZero();
        assertThat(result.done()).isGreaterThanOrEqualTo(5);

        for (Member m : List.of(a, b)) {
            assertThat(savedHash(m)).isEqualTo(bundle).isEqualTo(expectedHash(m));
            assertThat(courseKeys(m)).containsExactly(courseKey("자료구조", 1), courseKey("운영체제", 2), courseKey("네트워크", 3));
        }
        assertThat(savedHash(excluded)).isNull();                                          // 조건도 지금 기준으로 다시 봄
        assertThat(groups(a, DEPT)).doesNotContain(bundle);   // 숨긴 묶음은 계속 숨김
        assertThat(hidden()).hasSize(2).allSatisfy(h -> {
            assertThat(h.get("key_version")).isEqualTo(TimetableShareHash.VERSION);
            assertThat(h.get("kept").toString()).isEqualTo("1");                           // 숨긴 날짜(보관 기간)는 그대로
        });
        assertThat(hidden().get(0).get("content_key")).isEqualTo(bundle);
        assertThat(hidden().get(1).get("content_key")).isEqualTo(courseKey("자료구조", 1));

        String adminHash = "SELECT share_hash FROM timetable_semester WHERE member_no IS NULL AND share_department = ? AND share_title = ?";
        assertThat(jdbcTemplate.queryForObject(adminHash, String.class, DEPT, "A반")).isEqualTo(TimetableShareHash.of(List.of(new TimetableShareHash.Course("AI개론", List.of()))));
        assertThat(jdbcTemplate.queryForObject(adminHash, String.class, DEPT, "과목 목록")).isNull();
        assertThat(jdbcTemplate.queryForList("SELECT c.name_key FROM timetable_course c JOIN timetable_semester s ON s.timetable_semester_id = c.timetable_semester_id WHERE s.share_department = ? AND s.member_no IS NULL", String.class, DEPT)).containsExactly("ai개론", "ai개론");

        assertThat(catalogService.recalculateOldKeys().done()).isZero();                   // 두 번째는 할 일 없음
    }

    // U4-7: 관리자가 학과를 넣거나 합치면 학과 비교값이 목록 번호로 바뀌고, 숨긴 묶음도 따라감
    @Test
    void 학과_목록에_넣거나_합치면_비교값이_목록_번호로_바뀌고_숨김도_따라감() throws Exception {
        Member a = sharing();
        Member b = student();
        b.setDepartment(OTHER_DEPT);
        memberRepository.save(b);
        addThree(b);
        setting(b, true);
        Long school = a.getSchool().getSchoolId();
        String bundle = savedHash(a);
        hide("BUNDLE", a, DepartmentKey.of(DEPT), bundle, TimetableShareHash.VERSION);
        String key = "SELECT share_department_key FROM timetable_semester WHERE member_no = ? AND year = ? AND term = ?";

        web.mvc.dto.school.SchoolDepartmentReqDto dto = new web.mvc.dto.school.SchoolDepartmentReqDto();
        dto.setDepartmentName(DEPT);
        Long id = adminDepartmentService.addDepartment(school, dto).departmentId();
        assertThat(jdbcTemplate.queryForObject(key, String.class, a.getMemberNo(), now.year(), now.term())).isEqualTo("d " + id);
        assertThat(jdbcTemplate.queryForObject(key, String.class, b.getMemberNo(), now.year(), now.term())).isEqualTo(DepartmentKey.of(OTHER_DEPT));
        assertThat(jdbcTemplate.queryForList("SELECT department_key FROM timetable_catalog_hidden WHERE summary = ?", String.class, DEPT)).containsExactly("d " + id);

        web.mvc.dto.school.SchoolDepartmentReqDto merge = new web.mvc.dto.school.SchoolDepartmentReqDto();
        merge.setMergeName(OTHER_DEPT);
        adminDepartmentService.merge(school, id, merge);
        assertThat(jdbcTemplate.queryForObject(key, String.class, b.getMemberNo(), now.year(), now.term())).isEqualTo("d " + id);
        assertThat(savedHash(a)).isEqualTo(bundle);                                         // 내용 비교값은 그대로
    }

    @RepeatedTest(5)
    void 다시_계산하는_중에_과목을_바꿔도_마지막_내용과_맞음() throws Exception {
        Member a = sharing();
        makeOld(a, "1".repeat(64), "2".repeat(64));
        together(List.of(() -> catalogService.recalculateOldKeys().failed() == 0 ? 200 : 500,
                call(post(path() + "/courses"), a, course("동시", null, 4, "09:00", "10:00"))), 200, 201);
        assertThat(savedHash(a)).isEqualTo(expectedHash(a));
        assertThat(courseKeys(a)).hasSize(4).contains(courseKey("자료구조", 1), courseKey("동시", 4));
    }
}
