package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.domain.Member;
import web.mvc.dto.timetable.CourseReqDto;
import web.mvc.dto.timetable.CourseTimeDto;
import web.mvc.service.BoardService;
import web.mvc.service.TimetableService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * U6 홈 (GET /home): 프로필 줄(본인 정보만), 오늘 시간표(시간표 없음·오늘 수업 없음·자정 경계·주간표 과목 자르지 않음),
 * 미팅(종류별 2개·제한 중일 때만), 게시판 미리보기(종류별 최신 글·24시간 새 글·쿼리 2번·익명), 인기글, 관리자(학교 없음), 글·모임이 0개인 학교
 * - spring.jpa.open-in-view=false: 섹션 DTO가 각 서비스 트랜잭션 안에서 만들어지는지 (밖에서 지연 로딩하면 실패)
 */
@SpringBootTest(properties = {"spring.jpa.open-in-view=false", "spring.jpa.properties.hibernate.generate_statistics=true"})
@AutoConfigureMockMvc
class HomeApiTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime WED = LocalDateTime.of(2026, 12, 16, 10, 0);       // 2026 2학기(12/20까지), 수요일
    private static final LocalDateTime FRI_NEXT = LocalDateTime.of(2026, 12, 25, 18, 0);

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private TimetableService timetableService;
    @Autowired private BoardService boardService;
    @Autowired private EntityManagerFactory entityManagerFactory;

    @MockBean private Clock clock;

    private final AtomicReference<Instant> now = new AtomicReference<>();
    private final AtomicReference<ZoneId> zone = new AtomicReference<>(SEOUL);

    @BeforeEach
    void setUp() {
        given(clock.getZone()).willAnswer(inv -> zone.get());
        given(clock.instant()).willAnswer(inv -> now.get());
        zone.set(SEOUL);
        now.set(WED.atZone(SEOUL).toInstant());
        fx.cleanUp();
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM board WHERE title LIKE 'u6h-%'");
        fx.cleanUp();
    }

    // 글·모임이 하나도 없는 학교 (다른 테스트 글과 섞이지 않게). offset으로 서로 다른 학교
    private String emptySchool(int offset) {
        return jdbcTemplate.queryForObject("SELECT s.school_name FROM school s WHERE NOT EXISTS (SELECT 1 FROM board b WHERE b.school_id = s.school_id) "
                + "ORDER BY s.school_id LIMIT 1 OFFSET ?", String.class, offset);
    }

    private Member student(String school) {
        return fx.applicant(school, "MALE", "컴소과");
    }

    private JsonNode home(Member m) throws Exception {
        return objectMapper.readTree(homeBody(m));
    }

    private String homeBody(Member m) throws Exception {
        return mockMvc.perform(get("/home").header("Authorization", testMembers.bearer(m)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static JsonNode previewOf(JsonNode h, String type) {
        for (JsonNode row : h.get("boardPreview").get("data")) if (row.get("boardType").asText().equals(type)) return row;
        throw new AssertionError("no preview row " + type);
    }

    private void course(Member m, String name, int day, String start, String end) {
        CourseReqDto c = new CourseReqDto();
        c.setName(name);
        c.setRoom("A101");
        c.setProfessor("가교수");
        c.setTimes(List.of(new CourseTimeDto(day, LocalTime.parse(start), LocalTime.parse(end))));
        timetableService.addCourse(m.getMemberNo(), 2026, "FALL", c);
    }

    private long board(Member writer, String title, String type) throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("title", title);
        b.put("content", "내용");
        b.put("scope", "SCHOOL");
        b.put("boardType", type);
        return objectMapper.readTree(mockMvc.perform(post("/boards").header("Authorization", testMembers.bearer(writer))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(b)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("boardId").asLong();
    }

    private static List<Long> ids(JsonNode list) {
        List<Long> ids = new ArrayList<>();
        list.forEach(n -> ids.add(n.get("boardId").asLong()));
        return ids;
    }

    @Test
    void 로그인_안_하면_401_학교_인증_전이면_403() throws Exception {
        mockMvc.perform(get("/home")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/home").header("Authorization", testMembers.bearer(testMembers.createUnverified()))).andExpect(status().isForbidden());
    }

    @Test
    void 글과_모임이_0개인_학교도_200_시간표_없음() throws Exception {
        JsonNode h = home(student(emptySchool(0)));
        assertThat(h.get("admin").asBoolean()).isFalse();
        assertThat(h.get("now").asText()).startsWith("2026-12-16T10:00");
        JsonNode tt = h.get("timetable");
        assertThat(tt.get("error").isNull()).isTrue();
        assertThat(tt.get("data").get("hasTimetable").asBoolean()).isFalse();
        assertThat(tt.get("data").get("year").asInt()).isEqualTo(2026);
        assertThat(tt.get("data").get("term").asText()).isEqualTo("FALL");
        assertThat(tt.get("data").get("courses")).isEmpty();
        assertThat(h.get("myMeetings").get("data")).isEmpty();
        JsonNode om = h.get("openMeetings").get("data");
        assertThat(om.get("dept")).isEmpty();
        assertThat(om.get("deptTotal").asInt()).isZero();
        assertThat(om.get("school")).isEmpty();
        assertThat(om.get("restriction").isNull()).isTrue();
        assertThat(h.get("popular").get("data")).isEmpty();
        assertThat(h.get("timetable").get("data").get("weekCourses")).isEmpty();
        // 게시판 미리보기: 글이 없어도 4종류가 고정 순서로, 최신 글 없음·새 글 0
        JsonNode preview = h.get("boardPreview").get("data");
        assertThat(preview).hasSize(4);
        assertThat(List.of(preview.get(0).get("boardType").asText(), preview.get(1).get("boardType").asText(),
                preview.get(2).get("boardType").asText(), preview.get(3).get("boardType").asText()))
                .containsExactly("FREE", "SECRET", "INFO", "MEETING_REVIEW");
        preview.forEach(row -> {
            assertThat(row.get("latest").isNull()).isTrue();
            assertThat(row.get("newCount").asLong()).isZero();
        });
        for (String s : List.of("profile", "timetable", "myMeetings", "openMeetings", "popular", "boardPreview")) {
            assertThat(h.get(s).get("error").isNull()).as(s).isTrue();
        }
    }

    @Test
    void 오늘_수업만_시작_순서로_교수와_학점은_없음() throws Exception {
        Member me = student(emptySchool(0));
        course(me, "오후 수업", 3, "13:00", "14:15");
        course(me, "아침 수업", 3, "09:00", "10:15");
        course(me, "목요일 수업", 4, "09:00", "10:15");
        JsonNode d = home(me).get("timetable").get("data");
        assertThat(d.get("hasTimetable").asBoolean()).isTrue();
        assertThat(d.get("date").asText()).isEqualTo("2026-12-16");
        assertThat(d.get("dayOfWeek").asInt()).isEqualTo(3);
        assertThat(d.get("courses")).hasSize(2);
        assertThat(d.get("courses").get(0).get("name").asText()).isEqualTo("아침 수업");
        assertThat(d.get("courses").get(0).get("startTime").asText()).startsWith("09:00");
        assertThat(d.get("courses").get(0).get("room").asText()).isEqualTo("A101");
        assertThat(d.get("courses").get(1).get("name").asText()).isEqualTo("오후 수업");
        assertThat(d.get("courses").get(0).has("professor")).isFalse();
        assertThat(d.get("courses").get(0).has("credit")).isFalse();
    }

    @Test
    void 시간표는_있는데_오늘_수업_없음() throws Exception {
        Member me = student(emptySchool(0));
        course(me, "목요일 수업", 4, "09:00", "10:15");
        JsonNode d = home(me).get("timetable").get("data");
        assertThat(d.get("hasTimetable").asBoolean()).isTrue();
        assertThat(d.get("courses")).isEmpty();
    }

    @Test
    void 자정_경계_UTC로는_어제여도_서울_기준_오늘_요일() throws Exception {
        Member me = student(emptySchool(0));
        course(me, "화요일 수업", 2, "09:00", "10:15");
        course(me, "수요일 수업", 3, "09:00", "10:15");
        // UTC 12/15(화) 15:05 = 서울 12/16(수) 00:05. 시계 시간대가 UTC여도 서울 기준
        zone.set(ZoneOffset.UTC);
        now.set(LocalDateTime.of(2026, 12, 15, 15, 5).toInstant(ZoneOffset.UTC));
        JsonNode h = home(me);
        assertThat(h.get("now").asText()).startsWith("2026-12-16T00:05");
        JsonNode d = h.get("timetable").get("data");
        assertThat(d.get("date").asText()).isEqualTo("2026-12-16");
        assertThat(d.get("dayOfWeek").asInt()).isEqualTo(3);
        assertThat(d.get("courses")).singleElement().satisfies(c -> assertThat(c.get("name").asText()).isEqualTo("수요일 수업"));
    }

    @Test
    void 계절학기_날짜면_그_학기_시간표() throws Exception {
        Member me = student(emptySchool(0));
        CourseReqDto c = new CourseReqDto();
        c.setName("겨울 계절");
        c.setTimes(List.of(new CourseTimeDto(1, LocalTime.of(10, 0), LocalTime.of(12, 0))));
        timetableService.addCourse(me.getMemberNo(), 2026, "WINTER", c);
        now.set(LocalDateTime.of(2026, 12, 21, 9, 0).atZone(SEOUL).toInstant());     // 월요일, 겨울 계절학기 시작
        JsonNode d = home(me).get("timetable").get("data");
        assertThat(d.get("term").asText()).isEqualTo("WINTER");
        assertThat(d.get("courses")).singleElement().satisfies(x -> assertThat(x.get("name").asText()).isEqualTo("겨울 계절"));
    }

    @Test
    void 모집_중_종류별_최대_2개와_전체_개수_다른_학교_모임은_안_나옴() throws Exception {
        String mine = emptySchool(0);
        String other = emptySchool(1);
        for (int size : new int[]{2, 3, 4}) fx.openMeeting("DEPT", size, List.of(mine), FRI_NEXT, null);
        fx.openMeeting("DEPT", 2, List.of(other), FRI_NEXT, null);
        fx.openMeeting("SCHOOL", 2, List.of(mine, other), FRI_NEXT, null);
        JsonNode om = home(student(mine)).get("openMeetings").get("data");
        assertThat(om.get("dept")).hasSize(2);
        assertThat(om.get("deptTotal").asInt()).isEqualTo(3);
        assertThat(om.get("school")).hasSize(1);
        assertThat(om.get("schoolTotal").asInt()).isEqualTo(1);
        assertThat(om.get("restriction").isNull()).isTrue();
    }

    @Test
    void 제한_정보는_제한_중일_때만() throws Exception {
        Member me = student(emptySchool(0));
        jdbcTemplate.update("INSERT INTO meeting_warning (member_no, reason, `count`, meeting_match_id, reg_date) VALUES (?, 'LATE_CANCEL', 1, NULL, ?)",
                me.getMemberNo(), WED.minusDays(1));
        assertThat(home(me).get("openMeetings").get("data").get("restriction").isNull()).isTrue();      // 경고 1회: 제한 아님

        jdbcTemplate.update("INSERT INTO meeting_warning (member_no, reason, `count`, meeting_match_id, reg_date) VALUES (?, 'NO_SHOW', 2, NULL, ?)",
                me.getMemberNo(), WED.minusHours(1));
        JsonNode r = home(me).get("openMeetings").get("data").get("restriction");
        assertThat(r.get("restrictedUntil").asText()).startsWith("2027-01-15T09:00");
        assertThat(r.get("total").asInt()).isEqualTo(3);
    }

    @Test
    void 게시판_미리보기는_종류별_최신_글_하나_다른_학교_전체_숨긴_글_정지_회원_글은_빠짐() throws Exception {
        String mine = emptySchool(0);
        Member writer = student(mine);
        long free1 = board(writer, "u6h-free1", "FREE");
        long free2 = board(writer, "u6h-free2", "FREE");
        long info = board(writer, "u6h-info", "INFO");
        // 섞이면 안 되는 글: 다른 학교, 전체 게시판, 숨긴 글, 정지 회원 글 (전부 자유 게시판, free2보다 나중)
        board(student(emptySchool(1)), "u6h-other", "FREE");
        Map<String, Object> all = Map.of("title", "u6h-all", "content", "내용", "scope", "ALL", "boardType", "FREE");
        mockMvc.perform(post("/boards").header("Authorization", testMembers.bearer(writer)).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(all))).andExpect(status().isCreated());
        long hidden = board(writer, "u6h-hidden", "FREE");
        jdbcTemplate.update("UPDATE board SET status = 'HIDDEN' WHERE board_id = ?", hidden);
        Member suspended = student(mine);
        board(suspended, "u6h-suspended", "FREE");
        jdbcTemplate.update("UPDATE member SET status = 'SUSPENDED' WHERE member_no = ?", suspended.getMemberNo());
        jdbcTemplate.update("UPDATE board SET reg_date = ? WHERE title LIKE 'u6h-%'", WED.minusHours(1));   // 글 시각은 DB 시각이라 테스트 시계(WED) 기준으로 맞춤

        JsonNode h = home(student(mine));
        JsonNode free = previewOf(h, "FREE");
        assertThat(free.get("latest").get("boardId").asLong()).isEqualTo(free2);
        assertThat(free.get("latest").get("title").asText()).isEqualTo("u6h-free2");
        assertThat(free.get("latest").get("writer").asText()).isEqualTo(writer.getName());
        assertThat(free.get("latest").get("anonymous").asBoolean()).isFalse();
        assertThat(free.get("newCount").asLong()).isEqualTo(2);                         // free1·free2만 (숨긴·정지·다른 학교·전체 제외)
        assertThat(previewOf(h, "INFO").get("latest").get("boardId").asLong()).isEqualTo(info);
        assertThat(previewOf(h, "SECRET").get("latest").isNull()).isTrue();
        assertThat(previewOf(h, "MEETING_REVIEW").get("newCount").asLong()).isZero();
        assertThat(free1).isLessThan(free2);
        // 미리보기는 작은 DTO: 본문·작성자 상세가 없음
        assertThat(free.get("latest").has("content")).isFalse();
        assertThat(free.get("latest").has("member")).isFalse();
        assertThat(free.get("latest").has("viewCount")).isFalse();
    }

    @Test
    void 비밀_게시판_미리보기는_작성자_정보가_응답에_아예_없음() throws Exception {
        String mine = emptySchool(0);
        Member writer = student(mine);
        board(writer, "u6h-secret", "SECRET");
        String body = homeBody(student(mine));
        JsonNode latest = previewOf(objectMapper.readTree(body), "SECRET").get("latest");
        assertThat(latest.get("title").asText()).isEqualTo("u6h-secret");          // 제목은 기존 규칙대로 보임
        assertThat(latest.get("anonymous").asBoolean()).isTrue();
        assertThat(latest.get("writer").isNull()).isTrue();
        assertThat(body).doesNotContain(writer.getName()).doesNotContain(writer.getId());
    }

    @Test
    void 새_글_수는_24시간_경계_포함() throws Exception {
        String mine = emptySchool(0);
        Member writer = student(mine);
        long exactly = board(writer, "u6h-24h", "FREE");
        long older = board(writer, "u6h-24h1m", "FREE");
        long recent = board(writer, "u6h-now", "FREE");
        jdbcTemplate.update("UPDATE board SET reg_date = ? WHERE board_id = ?", WED.minusHours(24), exactly);
        jdbcTemplate.update("UPDATE board SET reg_date = ? WHERE board_id = ?", WED.minusHours(24).minusMinutes(1), older);
        jdbcTemplate.update("UPDATE board SET reg_date = ? WHERE board_id = ?", WED.minusMinutes(5), recent);
        JsonNode free = previewOf(home(student(mine)), "FREE");
        assertThat(free.get("newCount").asLong()).isEqualTo(2);                         // 정확히 24시간 전은 셈, 24시간 1분 전은 안 셈
        assertThat(free.get("latest").get("boardId").asLong()).isEqualTo(recent);
    }

    @Test
    void 인기글_3개는_점수순이고_인기글에_오른_글도_그_종류의_최신_글이면_미리보기에_나옴() throws Exception {
        String mine = emptySchool(0);
        Member writer = student(mine);
        List<Long> made = new ArrayList<>();
        for (int i = 0; i < 5; i++) made.add(board(writer, "u6h-p" + i, "FREE"));
        jdbcTemplate.update("UPDATE board SET like_count = 30 WHERE board_id = ?", made.get(4));
        jdbcTemplate.update("UPDATE board SET like_count = 20 WHERE board_id = ?", made.get(1));
        jdbcTemplate.update("UPDATE board SET like_count = 10 WHERE board_id = ?", made.get(2));
        JsonNode h = home(student(mine));
        assertThat(ids(h.get("popular").get("data"))).containsExactly(made.get(4), made.get(1), made.get(2));
        assertThat(previewOf(h, "FREE").get("latest").get("boardId").asLong()).isEqualTo(made.get(4));   // 미리보기는 인기글과 따로 (제외하지 않음)
    }

    @Test
    void 게시판_미리보기_쿼리_수는_종류_수와_상관없음() throws Exception {
        String one = emptySchool(0);
        String four = emptySchool(1);
        Member oneWriter = student(one);
        board(oneWriter, "u6h-q-free", "FREE");
        Member fourWriter = student(four);
        for (String type : List.of("FREE", "SECRET", "INFO", "MEETING_REVIEW")) board(fourWriter, "u6h-q-" + type, type);
        Member oneViewer = student(one);
        Member fourViewer = student(four);
        LocalDateTime since = WED.minusHours(24);

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        boardService.getSchoolPreview(oneViewer.getMemberNo(), since);
        long withOne = stats.getPrepareStatementCount();
        stats.clear();
        List<web.mvc.dto.home.BoardPreviewResDto> rows = boardService.getSchoolPreview(fourViewer.getMemberNo(), since);
        long withFour = stats.getPrepareStatementCount();

        assertThat(rows).allSatisfy(r -> assertThat(r.latest()).isNotNull());
        assertThat(withFour).isEqualTo(withOne);
        assertThat(withFour).isEqualTo(3);                                              // 회원 1 + 종류별 요약 1 + 글 묶음 1
    }

    @Test
    void 프로필_줄은_본인_닉네임_학과_학교만_이메일_생년월일_아이디는_없음() throws Exception {
        String mine = emptySchool(0);
        Member me = student(mine);                                                      // 대표 사진 1장 (fx.applicant)
        String body = homeBody(me);
        JsonNode p = objectMapper.readTree(body).get("profile").get("data");
        assertThat(p.get("name").asText()).isEqualTo(me.getName());
        assertThat(p.get("department").asText()).isEqualTo("컴소과");
        assertThat(p.get("schoolName").asText()).isEqualTo(mine);
        assertThat(p.get("schoolVerified").asBoolean()).isTrue();
        assertThat(p.get("photoUrl").asText()).isNotBlank();
        assertThat(p.size()).isEqualTo(5);
        assertThat(body).doesNotContain(me.getEmail()).doesNotContain(me.getId()).doesNotContain("2000-01-01")
                .doesNotContain("\"email\"").doesNotContain("\"birthDate\"");
    }

    @Test
    void 프로필_사진이_없으면_null() throws Exception {
        Member me = student(emptySchool(0));
        jdbcTemplate.update("DELETE FROM member_photo WHERE member_no = ?", me.getMemberNo());
        assertThat(home(me).get("profile").get("data").get("photoUrl").isNull()).isTrue();
    }

    @Test
    void 주간표_과목은_자르지_않음_저장_한도_30개와_한도를_넘긴_35개_모두_그대로() throws Exception {
        Member me = student(emptySchool(0));
        for (int i = 0; i < 30; i++) course(me, "과목" + i, 1 + i % 5, String.format("%02d:00", 8 + i % 10), String.format("%02d:50", 8 + i % 10));
        JsonNode d = home(me).get("timetable").get("data");
        assertThat(d.get("weekCourses")).hasSize(30);
        assertThat(d.get("weekCourses").get(0).get("times").get(0).get("dayOfWeek").asInt()).isBetween(1, 5);
        assertThat(d.get("weekCourses").get(0).has("professor")).isFalse();

        // 저장 한도(30)를 DB로 우회해 넘긴 경우도 홈은 하나도 자르지 않음 (시간 없는 온라인 과목 포함)
        Long semesterId = jdbcTemplate.queryForObject("SELECT timetable_semester_id FROM timetable_semester WHERE member_no = ?", Long.class, me.getMemberNo());
        for (int i = 0; i < 5; i++) {
            jdbcTemplate.update("INSERT INTO timetable_course (timetable_semester_id, name, credit, major, exclude_from_gpa, color_index, source, reg_date, mod_date) "
                    + "VALUES (?, ?, 3.0, 0, 0, 0, 'MANUAL', NOW(6), NOW(6))", semesterId, "온라인" + i);
        }
        assertThat(home(me).get("timetable").get("data").get("weekCourses")).hasSize(35);
    }

    @Test
    void 관리자는_본인_프로필과_본인_시간표만_학교_섹션은_없음() throws Exception {
        Member admin = testMembers.create("ROLE_ADMIN");
        course(admin, "관리자 과목", 3, "13:00", "14:15");
        course(student(emptySchool(0)), "학생 과목", 3, "09:00", "10:00");                 // 다른 회원 시간표는 안 섞임
        String body = homeBody(admin);
        JsonNode h = objectMapper.readTree(body);
        assertThat(h.get("admin").asBoolean()).isTrue();
        JsonNode p = h.get("profile").get("data");
        assertThat(h.get("profile").get("error").isNull()).isTrue();
        assertThat(p.get("name").asText()).isEqualTo(admin.getName());
        assertThat(p.get("schoolName").isNull()).isTrue();
        assertThat(p.get("schoolVerified").asBoolean()).isFalse();
        assertThat(p.size()).isEqualTo(5);
        assertThat(body).doesNotContain(admin.getEmail()).doesNotContain(admin.getId()).doesNotContain("2000-01-01")
                .doesNotContain("\"email\"").doesNotContain("\"birthDate\"").doesNotContain("\"id\"").doesNotContain("\"role\"");
        JsonNode t = h.get("timetable").get("data");
        assertThat(t.get("hasTimetable").asBoolean()).isTrue();
        assertThat(t.get("courses")).hasSize(1);
        assertThat(t.get("courses").get(0).get("name").asText()).isEqualTo("관리자 과목");
        assertThat(t.get("weekCourses")).hasSize(1);
        for (String s : List.of("myMeetings", "openMeetings", "boardPreview")) {
            assertThat(h.get(s).isNull()).as(s).isTrue();
        }
    }

    @Test
    void 관리자_인기글은_전체_게시판_글만_어떤_학교_SCHOOL_글도_안_섞임() throws Exception {
        Member writer = student(emptySchool(0));
        long school1 = board(writer, "u6h-adm-school1", "FREE");
        long school2 = board(student(emptySchool(1)), "u6h-adm-school2", "INFO");
        Map<String, Object> all = Map.of("title", "u6h-adm-all", "content", "내용", "scope", "ALL", "boardType", "FREE");
        long allId = objectMapper.readTree(mockMvc.perform(post("/boards").header("Authorization", testMembers.bearer(writer))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(all)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("boardId").asLong();
        jdbcTemplate.update("UPDATE board SET like_count = 100000 WHERE board_id IN (?, ?)", school1, school2);   // 점수는 학교 글이 훨씬 높음
        jdbcTemplate.update("UPDATE board SET like_count = 99999 WHERE board_id = ?", allId);
        jdbcTemplate.update("UPDATE board SET reg_date = ? WHERE title LIKE 'u6h-%'", WED.minusHours(1));

        JsonNode popular = home(testMembers.create("ROLE_ADMIN")).get("popular");
        assertThat(popular.get("error").isNull()).isTrue();
        assertThat(ids(popular.get("data"))).contains(allId).doesNotContain(school1, school2);
        popular.get("data").forEach(b -> assertThat(b.get("scope").asText()).isEqualTo("ALL"));
    }

    // ── 관리자 학교 선택 (2026-12-16) ──
    private long schoolIdOf(String name) {
        return jdbcTemplate.queryForObject("SELECT school_id FROM school WHERE school_name = ?", Long.class, name);
    }

    private JsonNode homeWithSchool(Member m, Object schoolId) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/home").param("schoolId", String.valueOf(schoolId)).header("Authorization", testMembers.bearer(m)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void 관리자가_학교를_고르면_그_학교_모임_게시판_미리보기_인기글을_보기만_내_미팅은_없음() throws Exception {
        String pick = emptySchool(0);
        String other = emptySchool(1);
        fx.openMeeting("DEPT", 2, List.of(pick), FRI_NEXT, null);
        fx.openMeeting("DEPT", 3, List.of(other), FRI_NEXT, null);
        Member writer = student(pick);
        long free = board(writer, "u6h-pick-free", "FREE");
        Member secretWriter = student(pick);
        board(secretWriter, "u6h-pick-secret", "SECRET");
        board(student(other), "u6h-other-free", "FREE");
        jdbcTemplate.update("UPDATE board SET reg_date = ? WHERE title LIKE 'u6h-%'", WED.minusHours(1));
        Member admin = testMembers.create("ROLE_ADMIN");

        JsonNode h = homeWithSchool(admin, schoolIdOf(pick));
        assertThat(h.get("admin").asBoolean()).isTrue();
        assertThat(h.get("viewSchool").get("schoolId").asLong()).isEqualTo(schoolIdOf(pick));
        assertThat(h.get("viewSchool").get("schoolName").asText()).isEqualTo(pick);
        assertThat(h.get("myMeetings").isNull()).isTrue();
        JsonNode om = h.get("openMeetings").get("data");
        assertThat(om.get("deptTotal").asInt()).isEqualTo(1);
        assertThat(om.get("dept").get(0).get("teamSize").asInt()).isEqualTo(2);
        assertThat(om.get("dept").get(0).get("classAtMeeting").isNull()).isTrue();          // 관리자 시간표와 상관없음
        assertThat(om.get("restriction").isNull()).isTrue();
        assertThat(previewOf(h, "FREE").get("latest").get("boardId").asLong()).isEqualTo(free);
        JsonNode secret = previewOf(h, "SECRET").get("latest");
        assertThat(secret.get("anonymous").asBoolean()).isTrue();
        assertThat(secret.get("writer").isNull()).isTrue();                                  // 관리자 보기에서도 익명 작성자는 안 보임
        assertThat(h.toString()).doesNotContain(secretWriter.getName()).doesNotContain(secretWriter.getId()).doesNotContain("u6h-other-free");   // 인기글에서도
        h.get("popular").get("data").forEach(b -> assertThat(b.get("title").asText()).isNotEqualTo("u6h-other-free"));
    }

    @Test
    void 관리자가_없는_학교나_사용_안_하는_학교를_보내면_안_고른_것과_같음() throws Exception {
        Member admin = testMembers.create("ROLE_ADMIN");
        JsonNode unknown = homeWithSchool(admin, 99_999_999L);
        assertThat(unknown.get("viewSchool").isNull()).isTrue();
        for (String s : List.of("myMeetings", "openMeetings", "boardPreview")) assertThat(unknown.get(s).isNull()).as(s).isTrue();

        String off = emptySchool(0);
        long offId = schoolIdOf(off);
        jdbcTemplate.update("UPDATE school SET active = FALSE WHERE school_id = ?", offId);
        try {
            JsonNode h = homeWithSchool(admin, offId);
            assertThat(h.get("viewSchool").isNull()).isTrue();
            assertThat(h.get("openMeetings").isNull()).isTrue();
        } finally {
            jdbcTemplate.update("UPDATE school SET active = TRUE WHERE school_id = ?", offId);
        }
    }

    @Test
    void 회원이_schoolId를_보내도_본인_학교_데이터만() throws Exception {
        String mine = emptySchool(0);
        String other = emptySchool(1);
        fx.openMeeting("DEPT", 2, List.of(mine), FRI_NEXT, null);
        fx.openMeeting("DEPT", 4, List.of(other), FRI_NEXT, null);
        board(student(other), "u6h-other-only", "FREE");
        jdbcTemplate.update("UPDATE board SET reg_date = ? WHERE title LIKE 'u6h-%'", WED.minusHours(1));

        JsonNode h = homeWithSchool(student(mine), schoolIdOf(other));
        assertThat(h.get("viewSchool").isNull()).isTrue();
        JsonNode om = h.get("openMeetings").get("data");
        assertThat(om.get("deptTotal").asInt()).isEqualTo(1);
        assertThat(om.get("dept").get(0).get("teamSize").asInt()).isEqualTo(2);
        assertThat(previewOf(h, "FREE").get("latest").isNull()).isTrue();
        assertThat(h.toString()).doesNotContain("u6h-other-only");
    }
}
