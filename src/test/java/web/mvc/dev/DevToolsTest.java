package web.mvc.dev;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.jwt.JWTUtil;
import web.mvc.service.EmailSender;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U5-2: dev 전용 테스트 계정·신청 목록. 운영(prod)에서는 동작하지 않음
@SpringBootTest
@AutoConfigureMockMvc
class DevToolsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DevTestMemberService devService;
    @Autowired private JWTUtil jwtUtil;
    @MockBean private EmailSender emailSender;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM meeting");
        jdbcTemplate.update("DELETE FROM meeting_warning WHERE member_no IN (SELECT member_no FROM member WHERE id LIKE 'devtest\\_%')");
        devService.deleteAll();
        testMembers.cleanUp();
    }

    @Test
    void 운영_프로필이면_도구가_꺼짐() {
        assertThat(DevToolsGuard.enabled(new MockEnvironment())).isFalse();                       // 프로필 없음
        MockEnvironment dev = new MockEnvironment();
        dev.setActiveProfiles("dev");
        assertThat(DevToolsGuard.enabled(dev)).isTrue();
        MockEnvironment prod = new MockEnvironment();
        prod.setActiveProfiles("prod");
        assertThat(DevToolsGuard.enabled(prod)).isFalse();
        MockEnvironment both = new MockEnvironment();
        both.setActiveProfiles("dev", "prod");
        assertThat(DevToolsGuard.enabled(both)).isFalse();                                        // 실수로 같이 켜도 꺼짐
        assertThatThrownBy(() -> new DevToolsGuard(prod).require()).isInstanceOf(IllegalStateException.class);
        // 빈 자체가 dev 프로필에서만 등록됨
        assertThat(DevToolsController.class.getAnnotation(Profile.class).value()).containsExactly("dev");
        assertThat(DevTestMemberService.class.getAnnotation(Profile.class).value()).containsExactly("dev");
    }

    @Test
    void 관리자만() throws Exception {
        mockMvc.perform(get("/admin/dev/test-members").header("Authorization", testMembers.bearer("ROLE_USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/features")).andExpect(jsonPath("$.devTools").value(true));
    }

    @Test
    void 테스트_계정_한_번에_만들고_그_계정으로_신청_매칭_목록_보기_한_번에_지우기() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        String body = "{\"groups\":[{\"school\":\"신구대학교\",\"department\":\"컴소과\",\"gender\":\"MALE\",\"count\":2},"
                + "{\"school\":\"신구대학교\",\"department\":\"경영과\",\"gender\":\"FEMALE\",\"count\":2}]}";
        JsonNode created = objectMapper.readTree(mockMvc.perform(post("/admin/dev/test-members").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(created).hasSize(4);
        assertThat(created.get(0).get("id").asText()).startsWith("devtest_");
        mockMvc.perform(get("/admin/dev/test-members").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(4));

        Long meetingId = fx.openMeeting("DEPT", 2, List.of("신구대학교"), LocalDateTime.now().plusDays(5).withNano(0), null);
        for (JsonNode m : created) {
            JsonNode t = objectMapper.readTree(mockMvc.perform(post("/admin/dev/test-members/" + m.get("memberNo").asLong() + "/token").header("Authorization", admin))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertThat(t.get("member").get("schoolVerified").asBoolean()).isTrue();
            mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", "Bearer " + t.get("token").asText()))
                    .andExpect(status().isCreated());                                              // 학교 인증·나이·사진·학과 다 갖춤
        }
        mockMvc.perform(get("/admin/dev/meetings/" + meetingId + "/applications").header("Authorization", admin))
                .andExpect(jsonPath("$.applications.length()").value(4))
                .andExpect(jsonPath("$.matches.length()").value(1))
                .andExpect(jsonPath("$.matches[0].teamA.length()").value(2));

        // 테스트 계정이 아닌 회원은 토큰 발급 안 됨
        mockMvc.perform(post("/admin/dev/test-members/" + testMembers.create("ROLE_USER").getMemberNo() + "/token").header("Authorization", admin))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/admin/dev/test-members").header("Authorization", admin)).andExpect(jsonPath("$.deleted").value(4));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM member WHERE id LIKE 'devtest\\_%'", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_match WHERE meeting_id = ?", Integer.class, meetingId)).isZero();
    }

    // 2026-12-10 로컬 확인 때 "이 계정으로 보기"로 바꿔도 4명 모두 첫 계정처럼 보인 문제 재현: 서버는 토큰마다 다른 회원으로 응답해야 함
    @Test
    void 테스트_계정_토큰은_계정마다_다르고_내_신청도_계정마다_따로() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        JsonNode created = objectMapper.readTree(mockMvc.perform(post("/admin/dev/test-members").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"groups\":[{\"school\":\"신구대학교\",\"department\":\"컴소과\",\"gender\":\"MALE\",\"count\":2},"
                        + "{\"school\":\"신구대학교\",\"department\":\"경영과\",\"gender\":\"FEMALE\",\"count\":2}]}"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        Long meetingId = fx.openMeeting("DEPT", 2, List.of("신구대학교"), LocalDateTime.now().plusDays(5).withNano(0), null);
        List<String> tokens = new ArrayList<>();
        for (JsonNode m : created) {
            JsonNode t = objectMapper.readTree(mockMvc.perform(post("/admin/dev/test-members/" + m.get("memberNo").asLong() + "/token").header("Authorization", admin))
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
            String token = t.get("token").asText();
            assertThat(jwtUtil.getMemberNo(token)).isEqualTo(m.get("memberNo").asLong());
            assertThat(t.get("member").get("memberNo").asLong()).isEqualTo(m.get("memberNo").asLong());
            tokens.add(token);
        }
        assertThat(new HashSet<>(tokens.stream().map(jwtUtil::getMemberNo).toList())).hasSize(4);

        mockMvc.perform(get("/admin/dev/test-members").header("Authorization", admin)).andExpect(jsonPath("$[0].applicationStatus").doesNotExist());
        mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", "Bearer " + tokens.get(0))).andExpect(status().isCreated());
        for (int i = 0; i < 4; i++) {
            String bearer = "Bearer " + tokens.get(i);
            mockMvc.perform(get("/meetings/my").header("Authorization", bearer)).andExpect(jsonPath("$.length()").value(i == 0 ? 1 : 0));
            mockMvc.perform(get("/meetings").header("Authorization", bearer)).andExpect(status().isOk());
            mockMvc.perform(get("/members/my").header("Authorization", bearer)).andExpect(jsonPath("$.memberNo").value(created.get(i).get("memberNo").asLong()));
        }
        // 나머지 3명도 신청 가능 → 2:2 매칭
        for (int i = 1; i < 4; i++) {
            mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", "Bearer " + tokens.get(i))).andExpect(status().isCreated());
        }
        mockMvc.perform(get("/meetings/my").header("Authorization", "Bearer " + tokens.get(3))).andExpect(jsonPath("$[0].status").value("MATCHED"));
        // dev 목록에 계정마다 지금 신청 상태
        mockMvc.perform(get("/admin/dev/test-members").header("Authorization", admin))
                .andExpect(jsonPath("$[0].applicationStatus").value("MATCHED"))
                .andExpect(jsonPath("$[0].matchId").isNumber())
                .andExpect(jsonPath("$[0].meetingId").value(meetingId));
    }

    // U5-3: dev 버튼 "링크 마감을 지금으로 당기기" → 바로 마감 처리(취소·경고)
    @Test
    void 링크_마감_당기기() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        objectMapper.readTree(mockMvc.perform(post("/admin/dev/test-members").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"groups\":[{\"school\":\"신구대학교\",\"department\":\"컴소과\",\"gender\":\"MALE\",\"count\":2},"
                        + "{\"school\":\"신구대학교\",\"department\":\"경영과\",\"gender\":\"FEMALE\",\"count\":2}]}")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .forEach(m -> {});
        Long meetingId = fx.openMeeting("DEPT", 2, List.of("신구대학교"), LocalDateTime.now().plusDays(5).withNano(0), null);
        for (Long no : jdbcTemplate.queryForList("SELECT member_no FROM member WHERE id LIKE 'devtest\\_%' ORDER BY member_no", Long.class)) {
            JsonNode t = objectMapper.readTree(mockMvc.perform(post("/admin/dev/test-members/" + no + "/token").header("Authorization", admin))
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
            mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", "Bearer " + t.get("token").asText()));
        }
        Long matchId = jdbcTemplate.queryForObject("SELECT meeting_match_id FROM meeting_match WHERE meeting_id = ?", Long.class, meetingId);
        mockMvc.perform(post("/admin/dev/matches/" + matchId + "/expire-link").header("Authorization", admin)).andExpect(jsonPath("$.expired").value(true));
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM meeting_match WHERE meeting_match_id = ?", String.class, matchId)).isEqualTo("CANCELED");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_warning WHERE meeting_match_id = ?", Integer.class, matchId)).isEqualTo(1);
        mockMvc.perform(post("/admin/dev/matches/" + matchId + "/expire-link").header("Authorization", admin)).andExpect(status().isConflict());
    }

    @Test
    void 모임_시각_당기기_늦은_취소_신고_가능_신고_마감() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        Long meetingId = fx.openMeeting("DEPT", 2, List.of("신구대학교"), LocalDateTime.now().plusDays(5).withNano(0), null);
        mockMvc.perform(post("/admin/dev/meetings/" + meetingId + "/shift-time").param("mode", "REPORT_OPEN").header("Authorization", admin))
                .andExpect(status().isOk());
        LocalDateTime meetAt = jdbcTemplate.queryForObject("SELECT meet_at FROM meeting WHERE meeting_id = ?", LocalDateTime.class, meetingId);
        assertThat(meetAt).isBetween(LocalDateTime.now().minusMinutes(62), LocalDateTime.now().minusMinutes(58));
        assertThat(jdbcTemplate.queryForObject("SELECT apply_end FROM meeting WHERE meeting_id = ?", LocalDateTime.class, meetingId)).isBefore(meetAt);
        mockMvc.perform(post("/admin/dev/meetings/" + meetingId + "/shift-time").param("mode", "LATE_CANCEL").header("Authorization", admin)).andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("SELECT meet_at FROM meeting WHERE meeting_id = ?", LocalDateTime.class, meetingId))
                .isBetween(LocalDateTime.now().plusHours(11), LocalDateTime.now().plusHours(13));
        mockMvc.perform(post("/admin/dev/meetings/" + meetingId + "/shift-time").param("mode", "NOPE").header("Authorization", admin)).andExpect(status().isBadRequest());
        mockMvc.perform(post("/admin/dev/meetings/" + meetingId + "/shift-time").param("mode", "REPORT_OPEN").header("Authorization", testMembers.bearer("ROLE_USER")))
                .andExpect(status().isForbidden());
    }
}
