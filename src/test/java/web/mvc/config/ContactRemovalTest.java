package web.mvc.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.support.TestMembers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U5-5 (V42): 개인 연락처 기능 삭제 확인. 표·API·키 설정이 없어야 함 (연락처 유도 차단 ContactPatternChecker는 별개라 그대로)
@SpringBootTest
@AutoConfigureMockMvc
class ContactRemovalTest {

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MockMvc mockMvc;
    @Autowired private TestMembers testMembers;
    @Autowired private Environment environment;

    @Test
    void member_contact_표가_없다() {
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'member_contact'", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '42' AND success = 1", Integer.class)).isEqualTo(1);
    }

    @Test
    void 연락처_API가_없다() throws Exception {
        String bearer = testMembers.bearer("ROLE_USER");
        mockMvc.perform(get("/members/my/contact").header("Authorization", bearer)).andExpect(status().is4xxClientError());
        mockMvc.perform(put("/members/my/contact").header("Authorization", bearer).contentType("application/json").content("{}"))
                .andExpect(status().is4xxClientError());
    }

    // 연락처 암호화 키 설정 참조가 없어야 함 (GitHub Secret 값은 운영 배포 30일 뒤 직접 삭제, DEPLOY_ENV 28장)
    @Test
    void 연락처_암호화_키_설정이_없다() {
        assertThat(environment.containsProperty("contact.encryption-key")).isFalse();
    }
}
