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
import web.mvc.service.TimetableService;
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
 * U6 홈 (GET /home): 오늘 시간표(시간표 없음·오늘 수업 없음·자정 경계), 미팅(종류별 2개·제한 중일 때만), 인기글·최신글(중복 제외·섞기·익명),
 * 관리자(학교 없음), 글·모임이 0개인 학교
 * - spring.jpa.open-in-view=false: 섹션 DTO가 각 서비스 트랜잭션 안에서 만들어지는지 (밖에서 지연 로딩하면 실패)
 */
@SpringBootTest(properties = "spring.jpa.open-in-view=false")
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
        return objectMapper.readTree(mockMvc.perform(get("/home").header("Authorization", testMembers.bearer(m)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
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
        assertThat(h.get("latest").get("data")).isEmpty();
        for (String s : List.of("timetable", "myMeetings", "openMeetings", "popular", "latest")) {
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
    void 최신글은_우리_학교_모든_종류_섞어서_5개_인기글에_나온_글은_빼고_비밀은_익명() throws Exception {
        String mine = emptySchool(0);
        Member writer = student(mine);
        Member viewer = student(mine);
        List<Long> made = new ArrayList<>();
        String[] types = {"FREE", "INFO", "MEETING_REVIEW", "FREE", "SECRET", "INFO", "FREE", "FREE", "INFO"};
        for (int i = 0; i < types.length; i++) made.add(board(writer, "u6h-" + i, types[i]));
        // 가장 최근 3개를 인기글로 (최신글과 겹치게)
        for (int i = 6; i < 9; i++) jdbcTemplate.update("UPDATE board SET like_count = ? WHERE board_id = ?", 10 + i, made.get(i));
        // 섞이면 안 되는 글: 다른 학교, 전체 게시판, 숨긴 글, 정지 회원 글
        Member otherWriter = student(emptySchool(1));
        board(otherWriter, "u6h-other", "FREE");
        Map<String, Object> all = Map.of("title", "u6h-all", "content", "내용", "scope", "ALL", "boardType", "FREE");
        mockMvc.perform(post("/boards").header("Authorization", testMembers.bearer(writer)).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(all))).andExpect(status().isCreated());
        long hidden = board(writer, "u6h-hidden", "FREE");
        jdbcTemplate.update("UPDATE board SET status = 'HIDDEN' WHERE board_id = ?", hidden);
        Member suspended = student(mine);
        board(suspended, "u6h-suspended", "FREE");
        jdbcTemplate.update("UPDATE member SET status = 'SUSPENDED' WHERE member_no = ?", suspended.getMemberNo());

        JsonNode h = home(viewer);
        List<Long> popular = ids(h.get("popular").get("data"));
        List<Long> latest = ids(h.get("latest").get("data"));
        assertThat(popular).containsExactly(made.get(8), made.get(7), made.get(6));
        assertThat(latest).containsExactly(made.get(5), made.get(4), made.get(3), made.get(2), made.get(1));
        assertThat(latest).doesNotContainAnyElementsOf(popular);
        JsonNode secret = h.get("latest").get("data").get(1);
        assertThat(secret.get("boardType").asText()).isEqualTo("SECRET");
        assertThat(secret.get("anonymous").asBoolean()).isTrue();
        assertThat(secret.get("member").isNull()).isTrue();
    }

    @Test
    void 관리자는_전체_인기글만_나머지_섹션은_없음() throws Exception {
        JsonNode h = home(testMembers.create("ROLE_ADMIN"));
        assertThat(h.get("admin").asBoolean()).isTrue();
        assertThat(h.get("popular").get("error").isNull()).isTrue();
        assertThat(h.get("popular").get("data").isArray()).isTrue();
        for (String s : List.of("timetable", "myMeetings", "openMeetings", "latest")) {
            assertThat(h.get(s).isNull()).as(s).isTrue();
        }
    }
}
