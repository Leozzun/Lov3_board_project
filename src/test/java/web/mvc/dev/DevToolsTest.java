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
import web.mvc.service.EmailSender;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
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
    @MockBean private EmailSender emailSender;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM meeting");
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
}
