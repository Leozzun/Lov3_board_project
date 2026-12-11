package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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
import web.mvc.service.EmailSender;
import web.mvc.service.FreeTimeService;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U6-a: 모집 중 목록의 공강 표시 classAtMeeting (내 시간표만, 학기마다 한 번 조회, 과목 내용 없음)
@SpringBootTest
@AutoConfigureMockMvc
class MeetingClassAtApiTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 10, 0);
    private static final LocalDateTime SPRING_MON = LocalDateTime.of(2027, 3, 8, 18, 0);     // 2027 봄학기 월요일
    private static final LocalDateTime FALL_MON = LocalDateTime.of(2027, 9, 6, 18, 0);       // 2027 가을학기 월요일
    private static final LocalDateTime WINTER_MON = LocalDateTime.of(2027, 12, 27, 18, 0);   // 2027 겨울 계절학기 월요일
    private static final String SCHOOL = "신구대학교";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private FreeTimeService freeTimeService;
    @Autowired private EntityManagerFactory emf;
    @MockBean private EmailSender emailSender;
    @MockBean private Clock clock;

    private final java.util.Set<Long> timetableMembers = new java.util.HashSet<>();

    @BeforeEach
    void setUp() {
        given(clock.getZone()).willReturn(ZONE);
        given(clock.instant()).willReturn(NOW.atZone(ZONE).toInstant());
        fx.cleanUp();
    }

    @AfterEach
    void cleanUp() {
        for (Long no : timetableMembers) jdbcTemplate.update("DELETE FROM timetable_semester WHERE member_no = ?", no);
        timetableMembers.clear();
        fx.cleanUp();
    }

    private Member student() {
        return fx.applicant(SCHOOL, "MALE", "컴소과");
    }

    private Long meeting(LocalDateTime at) {
        return fx.openMeeting("DEPT", 2, List.of(SCHOOL), at, null);
    }

    private void addCourse(Member m, int year, String term, String name, Object... times) throws Exception {
        timetableMembers.add(m.getMemberNo());
        mockMvc.perform(post("/timetables/" + year + "/" + term + "/courses").header("Authorization", testMembers.bearer(m))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", name, "room", "비밀강의실 707", "professor", "숨김교수", "times", List.of(times)))))
                .andExpect(status().isCreated());
    }

    private static Map<String, Object> time(int day, String start, String end) {
        return Map.of("dayOfWeek", day, "startTime", start, "endTime", end);
    }

    private String listBody(Member m) throws Exception {
        return mockMvc.perform(get("/meetings").header("Authorization", testMembers.bearer(m)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    // meetingId → classAtMeeting 노드 (키가 꼭 있어야 함: 없으면 null을 돌려주지 않고 실패)
    private Map<Long, JsonNode> classAt(Member m) throws Exception {
        Map<Long, JsonNode> result = new HashMap<>();
        for (JsonNode n : objectMapper.readTree(listBody(m)).get("meetings")) {
            assertThat(n.has("classAtMeeting")).as("classAtMeeting 키").isTrue();
            result.put(n.get("meetingId").asLong(), n.get("classAtMeeting"));
        }
        return result;
    }

    private long statements(Member m) throws Exception {
        Statistics st = emf.unwrap(SessionFactory.class).getStatistics();
        st.setStatisticsEnabled(true);
        try {
            st.clear();
            listBody(m);
            return st.getPrepareStatementCount();
        } finally {
            st.setStatisticsEnabled(false);
        }
    }

    @Test
    void 쿼리_수는_모임_수와_무관하고_학기마다_2번만_늘어남() throws Exception {
        Member me = student();
        addCourse(me, 2027, "SPRING", "봄 과목", time(1, "17:00", "18:30"));
        addCourse(me, 2027, "FALL", "가을 과목", time(1, "09:00", "10:30"));
        for (int i = 0; i < 3; i++) meeting(SPRING_MON.plusDays(7L * i));
        listBody(me);                                       // 처음 한 번 (준비 쿼리 차이 없애기)
        long three = statements(me);

        for (int i = 3; i < 9; i++) meeting(SPRING_MON.plusDays(7L * i));
        long nine = statements(me);
        assertThat(nine).as("같은 학기 모임 3개 vs 9개").isEqualTo(three);

        meeting(FALL_MON);
        long twoTerms = statements(me);
        assertThat(twoTerms).as("학기 하나 더 → 시간표 확인 1 + 시간대 1").isEqualTo(nine + 2);
    }

    @Test
    void 값은_수업있음_공강_시간표없음_그리고_신청경고와_같음() throws Exception {
        Member me = student();
        addCourse(me, 2027, "SPRING", "겹치는 과목", time(1, "19:00", "20:00"));       // 18:00 모임 2시간 안 → true
        addCourse(me, 2027, "SPRING", "온라인 과목");                                  // 시간 없음 → 영향 없음
        addCourse(me, 2027, "FALL", "끝나는 시각이 모임 시각", time(1, "16:30", "18:00")); // 18:00에 끝남 → 안 겹침 false
        Long overlap = meeting(SPRING_MON);
        Long tuesday = meeting(SPRING_MON.plusDays(1));                                // 화요일 수업 없음 → false
        Long endsAt = meeting(FALL_MON);
        Long winter = meeting(WINTER_MON);                                             // 계절학기 시간표 없음 → null

        Map<Long, JsonNode> v = classAt(me);
        assertThat(v.get(overlap).asBoolean()).isTrue();
        assertThat(v.get(tuesday).isBoolean() && !v.get(tuesday).asBoolean()).isTrue();
        assertThat(v.get(endsAt).isBoolean() && !v.get(endsAt).asBoolean()).isTrue();
        assertThat(v.get(winter).isNull()).isTrue();

        // 신청 직후 경고(hasClassAtMeeting)와 같은 판단
        assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), SPRING_MON).hasClass()).isTrue();
        assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), SPRING_MON.plusDays(1)).hasClass()).isFalse();
        assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), FALL_MON).hasClass()).isFalse();
        assertThat(freeTimeService.hasClassAtMeeting(me.getMemberNo(), WINTER_MON).hasTimetable()).isFalse();
    }

    @Test
    void 시간표가_없으면_null_온라인_과목만이면_공강() throws Exception {
        Member none = student();
        Member online = student();
        addCourse(online, 2027, "SPRING", "온라인 교양");
        Long id = meeting(SPRING_MON);

        assertThat(classAt(none).get(id).isNull()).isTrue();
        JsonNode o = classAt(online).get(id);
        assertThat(o.isBoolean() && !o.asBoolean()).isTrue();
    }

    @Test
    void 개인정보_과목_내용은_응답에_없고_다른_회원_수업은_내_값에_영향_없음() throws Exception {
        Member me = student();
        Member other = student();
        addCourse(me, 2027, "SPRING", "내비밀과목", time(2, "13:10", "14:40"));          // 화요일만
        addCourse(other, 2027, "SPRING", "남의비밀과목", time(1, "17:50", "19:20"));      // 모임 시각에 겹침
        Long id = meeting(SPRING_MON);

        String body = listBody(me);
        for (String secret : List.of("내비밀과목", "남의비밀과목", "비밀강의실", "숨김교수", "13:10", "14:40", "17:50", "19:20", "dayOfWeek", "startTime")) {
            assertThat(body).as(secret).doesNotContain(secret);
        }
        JsonNode mine = classAt(me).get(id);
        assertThat(mine.isBoolean() && !mine.asBoolean()).as("남의 수업은 안 섞임").isTrue();
        assertThat(classAt(other).get(id).asBoolean()).isTrue();
        assertThat(listBody(other)).doesNotContain("남의비밀과목").doesNotContain("17:50");
    }

    @Test
    void 관리자는_본인_시간표가_있어도_항상_null() throws Exception {
        Member admin = testMembers.verifySchool(testMembers.create("ROLE_ADMIN"), SCHOOL);     // 학교가 있는 관리자(나중 학교 선택 대비)
        addCourse(admin, 2027, "SPRING", "관리자 과목", time(1, "18:00", "19:00"));
        Long id = meeting(SPRING_MON);

        assertThat(classAt(admin).get(id).isNull()).isTrue();
    }

    @Test
    void 홈_모집_중_미팅에도_같은_값() throws Exception {
        Member me = student();
        addCourse(me, 2027, "SPRING", "겹치는 과목", time(1, "18:30", "19:30"));
        Long id = meeting(SPRING_MON);

        JsonNode home = objectMapper.readTree(mockMvc.perform(get("/home").header("Authorization", testMembers.bearer(me)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        JsonNode item = home.get("openMeetings").get("data").get("dept").get(0);
        assertThat(item.get("meetingId").asLong()).isEqualTo(id);
        assertThat(item.get("classAtMeeting").asBoolean()).isTrue();
        assertThat(home.toString()).doesNotContain("겹치는 과목");
    }
}
