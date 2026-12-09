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
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Member;
import web.mvc.service.EmailSender;
import web.mvc.service.MeetingAdminService;
import web.mvc.support.TestMembers;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U5-1: 미팅 모임 (과팅 초안 자동 생성 → 관리자 수정·승인, 학팅 등록, 사용자 목록, 상태 전환)
@SpringBootTest
@AutoConfigureMockMvc
class MeetingApiTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    // 기준: 2026-12-16(수) 10:00 → 다음 주 금요일 = 2026-12-25 18:00
    private static final LocalDateTime WED = LocalDateTime.of(2026, 12, 16, 10, 0);

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MeetingAdminService meetingAdminService;
    @MockBean private EmailSender emailSender;
    @MockBean private Clock clock;

    private final AtomicReference<Instant> now = new AtomicReference<>();
    private String admin;

    @BeforeEach
    void setUp() {
        given(clock.getZone()).willReturn(ZONE);
        given(clock.instant()).willAnswer(inv -> now.get());
        at(WED);
        jdbcTemplate.update("DELETE FROM meeting");
        jdbcTemplate.update("UPDATE school SET meeting_enabled = 0");
        admin = testMembers.bearer("ROLE_ADMIN");
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM meeting");
        jdbcTemplate.update("UPDATE school SET meeting_enabled = 0");
        testMembers.cleanUp();
    }

    private void at(LocalDateTime t) {
        now.set(t.atZone(ZONE).toInstant());
    }

    private Long schoolId(String name) {
        return jdbcTemplate.queryForObject("SELECT school_id FROM school WHERE school_name = ?", Long.class, name);
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, Object body) throws Exception {
        return mockMvc.perform(req.header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private JsonNode read(ResultActions r) throws Exception {
        return objectMapper.readTree(r.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    private void enable(String school) throws Exception {
        json(patch("/admin/schools/" + schoolId(school)), Map.of("meetingEnabled", true))
                .andExpect(status().isOk()).andExpect(jsonPath("$.meetingEnabled").value(true));
    }

    private Long createDept(String meetAt) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("kind", "DEPT", "teamSize", 3, "schoolIds", List.of(schoolId("신구대학교")), "meetAt", meetAt));
        return read(json(post("/admin/meetings"), body).andExpect(status().isCreated())).get("meetingId").asLong();
    }

    @Test
    void 관리자만() throws Exception {
        String user = testMembers.bearer("ROLE_USER");
        mockMvc.perform(get("/admin/meetings").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/meetings/drafts").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(get("/meetings")).andExpect(status().isUnauthorized());
    }

    @Test
    void 미팅을_켠_학교만_다음_주_금요일_초안_세_개_두_번_돌려도_하나씩() throws Exception {
        mockMvc.perform(post("/admin/meetings/drafts").header("Authorization", admin)).andExpect(jsonPath("$.created").value(0));   // 기본 꺼짐
        enable("신구대학교");
        mockMvc.perform(post("/admin/meetings/drafts").header("Authorization", admin)).andExpect(jsonPath("$.created").value(3));
        mockMvc.perform(post("/admin/meetings/drafts").header("Authorization", admin)).andExpect(jsonPath("$.created").value(0));
        assertThat(meetingAdminService.createWeeklyDrafts()).isZero();

        JsonNode list = read(mockMvc.perform(get("/admin/meetings?status=DRAFT").header("Authorization", admin)).andExpect(status().isOk()));
        assertThat(list).hasSize(3);
        for (JsonNode m : list) {
            assertThat(m.get("kind").asText()).isEqualTo("DEPT");
            assertThat(m.get("meetAt").asText()).isEqualTo("2026-12-25T18:00:00");
            assertThat(m.get("applyEnd").asText()).isEqualTo("2026-12-23T18:00:00");     // 이틀 전
            assertThat(m.get("endAt").asText()).isEqualTo("2026-12-25T20:00:00");        // + 2시간
            assertThat(m.get("weekStart").asText()).isEqualTo("2026-12-21");
            assertThat(m.get("auto").asBoolean()).isTrue();
            assertThat(m.get("schools").get(0).get("schoolName").asText()).isEqualTo("신구대학교");
            int size = m.get("teamSize").asInt();
            assertThat(m.get("genderCap").asInt()).isEqualTo(size * 8);                   // 16·24·32
        }
        assertThat(list.findValuesAsText("teamSize")).containsExactlyInAnyOrder("2", "3", "4");

        // 일요일 밤에 돌아도 "다음 주" = 다음 월요일부터인 주
        at(LocalDateTime.of(2026, 12, 20, 23, 0));
        assertThat(meetingAdminService.createWeeklyDrafts()).isEqualTo(0);              // 12-21 주는 이미 있음
        at(LocalDateTime.of(2026, 12, 21, 9, 0));
        assertThat(meetingAdminService.createWeeklyDrafts()).isEqualTo(3);              // 12-28 주
    }

    @Test
    void 승인하면_우리_학교_학교_인증_회원에게만_보임() throws Exception {
        Long id = createDept("2026-12-25T18:00:00");
        Member mine = testMembers.verifySchool(testMembers.create("ROLE_USER"), "신구대학교");
        Member other = testMembers.verifySchool(testMembers.create("ROLE_USER"), "서울대학교");
        Member unverified = testMembers.createUnverified();

        mockMvc.perform(get("/meetings").header("Authorization", testMembers.bearer(mine))).andExpect(jsonPath("$.meetings.length()").value(0));  // 초안은 안 보임
        mockMvc.perform(post("/admin/meetings/" + id + "/open").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("OPEN")).andExpect(jsonPath("$.applyStart").value("2026-12-16T10:00:00"));
        mockMvc.perform(post("/admin/meetings/" + id + "/open").header("Authorization", admin)).andExpect(status().isConflict());

        mockMvc.perform(get("/meetings").header("Authorization", testMembers.bearer(mine)))
                .andExpect(jsonPath("$.meetings.length()").value(1))
                .andExpect(jsonPath("$.meetings[0].teamSize").value(3))
                .andExpect(jsonPath("$.meetings[0].schools[0].schoolName").value("신구대학교"))
                .andExpect(jsonPath("$.meetings[0].genderCap").doesNotExist())
                .andExpect(jsonPath("$.meetings[0].schools[0].schoolId").value(schoolId("신구대학교")))
                .andExpect(jsonPath("$.now").value("2026-12-16T10:00:00"));                // 서버 시각 (마감 카운트다운 기준)
        mockMvc.perform(get("/meetings?kind=SCHOOL").header("Authorization", testMembers.bearer(mine))).andExpect(jsonPath("$.meetings.length()").value(0));
        mockMvc.perform(get("/meetings").header("Authorization", testMembers.bearer(other))).andExpect(jsonPath("$.meetings.length()").value(0));
        mockMvc.perform(get("/meetings").header("Authorization", testMembers.bearer(unverified))).andExpect(status().isForbidden());
        mockMvc.perform(get("/meetings?kind=X").header("Authorization", testMembers.bearer(mine))).andExpect(status().isBadRequest());
    }

    @Test
    void 수정_규칙_초안은_시각까지_모집_중은_정원과_소개글만() throws Exception {
        Long id = createDept("2026-12-25T18:00:00");
        json(put("/admin/meetings/" + id), Map.of("meetAt", "2026-12-24T19:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applyEnd").value("2026-12-22T19:00:00"))           // 마감도 다시 계산
                .andExpect(jsonPath("$.endAt").value("2026-12-24T21:00:00"));
        json(put("/admin/meetings/" + id), Map.of("applyEnd", "2026-12-24T19:00:00")).andExpect(status().isBadRequest());  // 만나는 시각과 같음
        json(put("/admin/meetings/" + id), Map.of("applyEnd", "2026-12-16T09:00:00")).andExpect(status().isBadRequest());  // 이미 지남
        json(put("/admin/meetings/" + id), Map.of("genderCap", 2)).andExpect(status().isBadRequest());                      // 팀 인원보다 작음
        json(put("/admin/meetings/" + id), Map.of("intro", "가".repeat(501))).andExpect(status().isBadRequest());

        mockMvc.perform(post("/admin/meetings/" + id + "/open").header("Authorization", admin)).andExpect(status().isOk());
        json(put("/admin/meetings/" + id), Map.of("meetAt", "2026-12-25T18:00:00")).andExpect(status().isConflict());
        json(put("/admin/meetings/" + id), Map.of("genderCap", 30, "intro", "  카페에서 만나요  "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.genderCap").value(30)).andExpect(jsonPath("$.intro").value("카페에서 만나요"));

        mockMvc.perform(post("/admin/meetings/" + id + "/cancel").header("Authorization", admin)).andExpect(jsonPath("$.status").value("CANCELED"));
        json(put("/admin/meetings/" + id), Map.of("intro", "x")).andExpect(status().isConflict());
        mockMvc.perform(post("/admin/meetings/" + id + "/cancel").header("Authorization", admin)).andExpect(status().isConflict());
    }

    @Test
    void 학팅은_학교_2곳_이상_과팅은_1곳() throws Exception {
        Long a = schoolId("신구대학교"), b = schoolId("서울대학교");
        json(post("/admin/meetings"), Map.of("kind", "SCHOOL", "teamSize", 2, "schoolIds", List.of(a), "meetAt", "2026-12-25T18:00:00")).andExpect(status().isBadRequest());
        json(post("/admin/meetings"), Map.of("kind", "SCHOOL", "teamSize", 2, "schoolIds", List.of(a, a), "meetAt", "2026-12-25T18:00:00")).andExpect(status().isBadRequest());
        json(post("/admin/meetings"), Map.of("kind", "DEPT", "teamSize", 2, "schoolIds", List.of(a, b), "meetAt", "2026-12-25T18:00:00")).andExpect(status().isBadRequest());
        json(post("/admin/meetings"), Map.of("kind", "DEPT", "teamSize", 5, "schoolIds", List.of(a), "meetAt", "2026-12-25T18:00:00")).andExpect(status().isBadRequest());
        json(post("/admin/meetings"), Map.of("kind", "DEPT", "teamSize", 2, "schoolIds", List.of(a), "meetAt", "2026-12-16T09:00:00")).andExpect(status().isBadRequest());
        json(post("/admin/meetings"), Map.of("kind", "SCHOOL", "teamSize", 4, "schoolIds", List.of(a, b), "meetAt", "2026-12-26T15:00:00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("SCHOOL"))
                .andExpect(jsonPath("$.auto").value(false))
                .andExpect(jsonPath("$.genderCap").value(32))
                .andExpect(jsonPath("$.schools.length()").value(2))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        Long id = read(mockMvc.perform(get("/admin/meetings?status=DRAFT").header("Authorization", admin))).get(0).get("meetingId").asLong();
        mockMvc.perform(post("/admin/meetings/" + id + "/open").header("Authorization", admin)).andExpect(status().isOk());
        Member seoul = testMembers.verifySchool(testMembers.create("ROLE_USER"), "서울대학교");
        mockMvc.perform(get("/meetings?kind=SCHOOL").header("Authorization", testMembers.bearer(seoul)))
                .andExpect(jsonPath("$.meetings.length()").value(1)).andExpect(jsonPath("$.meetings[0].schools.length()").value(2));
    }

    @Test
    void 상태_전환은_한_번만_마감_끝_승인_안_된_초안_취소() throws Exception {
        Long open = createDept("2026-12-25T18:00:00");
        Long draft = createDept("2026-12-25T18:00:00");
        mockMvc.perform(post("/admin/meetings/" + open + "/open").header("Authorization", admin)).andExpect(status().isOk());

        assertThat(meetingAdminService.updateStatuses()).containsExactly(0, 0, 0, 0);
        at(LocalDateTime.of(2026, 12, 23, 18, 0));                                          // 마감 시각
        assertThat(meetingAdminService.updateStatuses()).containsExactly(1, 0, 1, 0);
        assertThat(meetingAdminService.updateStatuses()).containsExactly(0, 0, 0, 0);
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM meeting WHERE meeting_id = ?", String.class, draft)).isEqualTo("CANCELED");
        mockMvc.perform(post("/admin/meetings/" + draft + "/open").header("Authorization", admin)).andExpect(status().isConflict());

        at(LocalDateTime.of(2026, 12, 25, 19, 59));
        assertThat(meetingAdminService.updateStatuses()).containsExactly(0, 0, 0, 0);
        at(LocalDateTime.of(2026, 12, 25, 20, 0));                                          // 끝 = 만나는 시각 + 2시간
        assertThat(meetingAdminService.updateStatuses()).containsExactly(0, 1, 0, 0);
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM meeting WHERE meeting_id = ?", String.class, open)).isEqualTo("DONE");
    }
}
