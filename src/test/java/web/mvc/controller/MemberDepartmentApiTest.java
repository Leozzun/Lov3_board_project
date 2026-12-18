package web.mvc.controller;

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
import web.mvc.repository.MemberRepository;
import web.mvc.service.EmailSender;
import web.mvc.support.TestMembers;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U4-7 3단계: 회원 학과 목록(내 학교, 숨김 제외, 출처 표시) + 학과 저장(목록에서 고르면 공식 이름과 id, 직접 입력이면 id 없음)
@SpringBootTest
@AutoConfigureMockMvc
class MemberDepartmentApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MemberRepository memberRepository;
    @MockBean private EmailSender emailSender;

    private Long shingu;
    private Long yonsei;

    @BeforeEach
    void setUp() {
        shingu = jdbcTemplate.queryForObject("SELECT school_id FROM school WHERE school_name = '신구대학교'", Long.class);
        yonsei = jdbcTemplate.queryForObject("SELECT school_id FROM school WHERE school_name = '연세대학교'", Long.class);
    }

    @AfterEach
    void cleanUp() {
        testMembers.cleanUp();
        jdbcTemplate.update("DELETE FROM school_department WHERE name_key LIKE 'u47%'");
    }

    // 이름은 'U47'로 시작 (비교값이 'u47…'라 정리하기 쉬움)
    private Long dept(Long schoolId, String name, String source, boolean hidden) {
        String key = web.mvc.util.DepartmentKey.of(name);
        jdbcTemplate.update("INSERT INTO school_department (school_id, department_name, name_key, source, hidden, reg_date, mod_date) VALUES (?, ?, ?, ?, ?, NOW(6), NOW(6))",
                schoolId, name, key, source, hidden);
        return jdbcTemplate.queryForObject("SELECT school_department_id FROM school_department WHERE school_id = ? AND name_key = ?", Long.class, schoolId, key);
    }

    private ResultActions save(String bearer, Map<String, Object> body) throws Exception {
        return mockMvc.perform(put("/members/my").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private List<String> names(String bearer) throws Exception {
        String res = mockMvc.perform(get("/members/my/school/departments").header("Authorization", bearer)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        List<String> out = new java.util.ArrayList<>();
        objectMapper.readTree(res).get("departments").forEach(n -> {
            String name = n.get("departmentName").asText();
            if (name.startsWith("U47")) out.add(name);
        });
        return out;
    }

    @Test
    void 내_학교의_숨기지_않은_학과만_이름순_출처는_공공데이터가_있을_때만() throws Exception {
        dept(shingu, "U47컴퓨터소프트웨어과", "ADMIN", false);
        dept(shingu, "U47간호학과", "ADMIN", false);
        dept(shingu, "U47숨긴과", "ADMIN", true);
        dept(yonsei, "U47다른학교과", "ADMIN", false);
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));

        assertThat(names(bearer)).containsExactly("U47간호학과", "U47컴퓨터소프트웨어과");
        boolean anyPublic = Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) > 0 FROM school_department WHERE school_id = ? AND source = 'PUBLIC' AND hidden = 0", Boolean.class, shingu));
        if (!anyPublic) {
            mockMvc.perform(get("/members/my/school/departments").header("Authorization", bearer)).andExpect(jsonPath("$.source").doesNotExist());
        }
        dept(shingu, "U47공공과", "PUBLIC", false);
        mockMvc.perform(get("/members/my/school/departments").header("Authorization", bearer)).andExpect(jsonPath("$.source").value("대학알리미"));
    }

    @Test
    void 응답에는_학과_번호와_이름만() throws Exception {
        dept(shingu, "U47필드과", "ADMIN", false);
        String res = mockMvc.perform(get("/members/my/school/departments").header("Authorization", testMembers.bearer(testMembers.create("ROLE_USER"))))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        var root = objectMapper.readTree(res);
        assertThat(root.fieldNames()).toIterable().containsExactlyInAnyOrder("departments", "source");
        assertThat(root.get("departments").get(0).fieldNames()).toIterable().containsExactlyInAnyOrder("departmentId", "departmentName");
    }

    @Test
    void 학교가_없으면_404() throws Exception {
        // /members/my/school/**는 학교 인증 화면이 쓰는 경로라 학교 인증 전 계정도 들어옴 → 서비스에서 404
        mockMvc.perform(get("/members/my/school/departments").header("Authorization", testMembers.bearer(testMembers.createUnverified())))
                .andExpect(status().isNotFound());
        Member admin = testMembers.createUnverified("ROLE_ADMIN", java.time.LocalDate.of(2000, 1, 1), "x");
        mockMvc.perform(get("/members/my/school/departments").header("Authorization", testMembers.bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void 목록에서_고르면_공식_이름과_id_직접_입력하면_id_없음() throws Exception {
        Long id = dept(shingu, "U47컴퓨터공학과", "ADMIN", false);
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);

        save(bearer, Map.of("department", "컴공", "departmentId", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.department").value("U47컴퓨터공학과"))
                .andExpect(jsonPath("$.departmentId").value(id));
        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getDepartmentId()).isEqualTo(id);

        save(bearer, Map.of("department", "U47내가 적은 과")).andExpect(status().isOk())
                .andExpect(jsonPath("$.department").value("U47내가 적은 과"))
                .andExpect(jsonPath("$.departmentId").doesNotExist());
        assertThat(memberRepository.findById(me.getMemberNo()).orElseThrow().getDepartmentId()).isNull();

        save(bearer, Map.of("department", "")).andExpect(status().isOk()).andExpect(jsonPath("$.department").doesNotExist());
    }

    @Test
    void 다른_학교_학과나_숨긴_학과는_고를_수_없음_이미_고른_학과는_숨겨도_그대로() throws Exception {
        Long other = dept(yonsei, "U47연세과", "ADMIN", false);
        Long hidden = dept(shingu, "U47숨김과", "ADMIN", true);
        Long mine = dept(shingu, "U47내과", "ADMIN", false);
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);

        save(bearer, Map.of("department", "x", "departmentId", other)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("목록에 없는 학과예요. 다시 골라 주세요."));
        save(bearer, Map.of("department", "x", "departmentId", hidden)).andExpect(status().isBadRequest());
        save(bearer, Map.of("department", "x", "departmentId", -1)).andExpect(status().isBadRequest());

        save(bearer, Map.of("department", "U47내과", "departmentId", mine)).andExpect(status().isOk());
        jdbcTemplate.update("UPDATE school_department SET hidden = 1 WHERE school_department_id = ?", mine);
        save(bearer, Map.of("department", "U47내과", "departmentId", mine)).andExpect(status().isOk())   // 지금 고른 학과는 숨겨도 다시 저장 가능
                .andExpect(jsonPath("$.departmentId").value(mine));
    }

    @Test
    void 관리자가_학과를_지우면_회원은_직접_입력으로_남음() throws Exception {
        Long id = dept(shingu, "U47없어질과", "ADMIN", false);
        Member me = testMembers.create("ROLE_USER");
        save(testMembers.bearer(me), Map.of("department", "U47없어질과", "departmentId", id)).andExpect(status().isOk());
        jdbcTemplate.update("DELETE FROM school_department WHERE school_department_id = ?", id);      // FK ON DELETE SET NULL
        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getDepartmentId()).isNull();
        assertThat(saved.getDepartment()).isEqualTo("U47없어질과");
    }
}
