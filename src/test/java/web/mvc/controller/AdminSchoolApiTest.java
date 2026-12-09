package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import web.mvc.service.EmailSender;
import web.mvc.support.TestMembers;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U2: 관리자 학교 관리 (학교 추가·수정·사용 안 함, 도메인 추가·삭제)
@SpringBootTest
@AutoConfigureMockMvc
class AdminSchoolApiTest {

    private static final String NAME = "U2테스트대학교";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @MockBean private EmailSender emailSender;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM school_domain_request WHERE domain LIKE 'u2r%'");
        jdbcTemplate.update("DELETE FROM school WHERE school_name LIKE ?", NAME + "%");
        jdbcTemplate.update("DELETE FROM email_verification WHERE email LIKE 'u2a-%'");
        testMembers.cleanUp();
    }

    private Long regionId(String sido, String sigungu) {
        return jdbcTemplate.queryForObject("SELECT region_id FROM region WHERE sido = ? AND sigungu = ?", Long.class, sido, sigungu);
    }

    private String body(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }

    @Test
    void 관리자만() throws Exception {
        String user = testMembers.bearer("ROLE_USER");
        mockMvc.perform(get("/admin/schools").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/schools").header("Authorization", user).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void 초기_학교_데이터_확인된_학교는_도메인과_사용_미확인은_사용_안_함() throws Exception {
        mockMvc.perform(get("/admin/schools").header("Authorization", testMembers.bearer("ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].schoolName", hasItem("신구대학교")))
                .andExpect(jsonPath("$[?(@.schoolName == '신구대학교')].domains[0].domain").value("g.shingu.ac.kr"))
                .andExpect(jsonPath("$[?(@.schoolName == '신구대학교')].regionName").value("경기 성남시"))
                // V27: 공식 자료로 확인한 학교는 도메인과 함께 사용, 미확인은 이름·지역만 사용 안 함
                .andExpect(jsonPath("$[?(@.schoolName == '연세대학교')].domains[0].domain").value("yonsei.ac.kr"))
                .andExpect(jsonPath("$[?(@.schoolName == '인하대학교')].regionName").value("인천 미추홀구"))
                .andExpect(jsonPath("$[?(@.schoolName == '한양대학교')].active").value(false))
                .andExpect(jsonPath("$[?(@.schoolName == '한양대학교')].domains.length()").value(0));
    }

    @Test
    void 학교_추가_도메인_추가_삭제_사용_안_함() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        Map<String, Object> school = new HashMap<>();
        school.put("schoolName", NAME);
        school.put("regionId", regionId("부산광역시", "전체"));
        Long id = objectMapper.readTree(mockMvc.perform(post("/admin/schools").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body(school)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.regionName").value("부산"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString()).get("schoolId").asLong();
        mockMvc.perform(post("/admin/schools").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(body(school)))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/admin/schools/" + id + "/domains").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("domain", " @U2Test.AC.KR ", "includeSubdomains", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.domains[0].domain").value("u2test.ac.kr"))
                .andExpect(jsonPath("$.domains[0].includeSubdomains").value(true));
        mockMvc.perform(post("/admin/schools/" + id + "/domains").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("domain", "u2test.ac.kr")))).andExpect(status().isConflict());
        mockMvc.perform(post("/admin/schools/" + id + "/domains").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("domain", "no_dot")))).andExpect(status().isBadRequest());

        // 하위 도메인 포함이라 mail.u2test.ac.kr로 코드 받기 가능 (학교 인증 전 계정)
        String user = testMembers.bearer(testMembers.createUnverified());
        mockMvc.perform(post("/members/my/school/code").header("Authorization", user).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("schoolEmail", "u2a-1@mail.u2test.ac.kr")))).andExpect(status().isOk())
                .andExpect(jsonPath("$.schoolName").value(NAME));

        // 사용 안 함 → 그 학교 메일로는 인증 불가
        mockMvc.perform(patch("/admin/schools/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("active", false)))).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(post("/members/my/school/code").header("Authorization", user).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("schoolEmail", "u2a-2@u2test.ac.kr")))).andExpect(status().isUnprocessableEntity());

        Long domainId = jdbcTemplate.queryForObject("SELECT school_domain_id FROM school_domain WHERE domain = 'u2test.ac.kr'", Long.class);
        mockMvc.perform(delete("/admin/schools/" + id + "/domains/" + domainId).header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.domains.length()").value(0));
    }

    private void request(String bearer, String email) throws Exception {
        mockMvc.perform(post("/members/my/school/requests").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("schoolEmail", email)))).andExpect(status().isOk());
    }

    @Test
    void 추가_요청_목록과_연결_새_학교_무시() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        request(testMembers.bearer("ROLE_USER"), "a@u2ra.ac.kr");
        request(testMembers.bearer("ROLE_USER"), "b@u2ra.ac.kr");
        request(testMembers.bearer("ROLE_USER"), "a@u2rb.ac.kr");
        request(testMembers.bearer("ROLE_USER"), "a@u2rc.ac.kr");
        mockMvc.perform(get("/admin/schools/requests").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.domain == 'u2ra.ac.kr')].requestCount").value(2))
                .andExpect(jsonPath("$[?(@.domain == 'u2rb.ac.kr')].lastRequestDate").exists());

        // 새 학교로 추가 → 그 학교 + 도메인, 목록에서 빠짐
        Map<String, Object> create = new HashMap<>();
        create.put("domain", "u2ra.ac.kr");
        create.put("schoolName", NAME + "A");
        create.put("regionId", regionId("부산광역시", "전체"));
        Long schoolId = objectMapper.readTree(mockMvc.perform(post("/admin/schools/requests/create").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body(create)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.domains[0].domain").value("u2ra.ac.kr"))
                .andReturn().getResponse().getContentAsString()).get("schoolId").asLong();

        // 기존 학교에 연결
        mockMvc.perform(post("/admin/schools/requests/link").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("domain", "u2rb.ac.kr", "schoolId", schoolId)))).andExpect(status().isOk())
                .andExpect(jsonPath("$.domains.length()").value(2));

        // 무시
        mockMvc.perform(post("/admin/schools/requests/ignore").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("domain", "u2rc.ac.kr")))).andExpect(status().isNoContent());
        mockMvc.perform(post("/admin/schools/requests/ignore").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("domain", "u2rc.ac.kr")))).andExpect(status().isNotFound());

        mockMvc.perform(get("/admin/schools/requests").header("Authorization", admin))
                .andExpect(jsonPath("$[?(@.domain =~ /u2r.*/)]").isEmpty());
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForList(
                "SELECT status FROM school_domain_request WHERE domain LIKE 'u2r%' ORDER BY domain", String.class))
                .containsExactly("CREATED", "CREATED", "LINKED", "IGNORED");
        mockMvc.perform(get("/admin/schools/requests").header("Authorization", testMembers.bearer("ROLE_USER"))).andExpect(status().isForbidden());
    }
}
