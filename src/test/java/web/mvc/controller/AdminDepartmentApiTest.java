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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import web.mvc.service.EmailSender;
import web.mvc.support.TestMembers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U4-7 1단계: 관리자 학교별 학과 목록 (추가·이름 바꾸기·숨김·해제, 비교값 중복 409, 다른 학교 학과는 404, 학과 칸 50자)
@SpringBootTest
@AutoConfigureMockMvc
class AdminDepartmentApiTest {

    private static final String SCHOOL = "U47학과테스트대학교";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @MockBean private EmailSender emailSender;

    private String admin;
    private Long schoolId;
    private Long otherSchoolId;

    @BeforeEach
    void setUp() {
        admin = testMembers.bearer("ROLE_ADMIN");
        Long regionId = jdbcTemplate.queryForObject("SELECT MIN(region_id) FROM region", Long.class);
        jdbcTemplate.update("INSERT INTO school (school_name, region_id, active, reg_date) VALUES (?, ?, 1, NOW(6)), (?, ?, 1, NOW(6))",
                SCHOOL, regionId, SCHOOL + "2", regionId);
        schoolId = jdbcTemplate.queryForObject("SELECT school_id FROM school WHERE school_name = ?", Long.class, SCHOOL);
        otherSchoolId = jdbcTemplate.queryForObject("SELECT school_id FROM school WHERE school_name = ?", Long.class, SCHOOL + "2");
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM school WHERE school_name LIKE ?", SCHOOL + "%");   // 학과는 ON DELETE CASCADE
        testMembers.cleanUp();
    }

    private ResultActions call(MockHttpServletRequestBuilder req, String bearer, Object body) throws Exception {
        if (body != null) req = req.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        return mockMvc.perform(req.header("Authorization", bearer));
    }

    private String url(Long school) {
        return "/admin/schools/" + school + "/departments";
    }

    private Long add(String name) throws Exception {
        String res = call(post(url(schoolId)), admin, Map.of("departmentName", name)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("departmentId").asLong();
    }

    @Test
    void 관리자만() throws Exception {
        String user = testMembers.bearer("ROLE_USER");
        call(get(url(schoolId)), user, null).andExpect(status().isForbidden());
        call(post(url(schoolId)), user, Map.of("departmentName", "간호학과")).andExpect(status().isForbidden());
        call(patch(url(schoolId) + "/1"), user, Map.of("hidden", true)).andExpect(status().isForbidden());
    }

    @Test
    void 추가하면_관리자_출처로_이름순_목록에_보임() throws Exception {
        call(post(url(schoolId)), admin, Map.of("departmentName", "  컴퓨터   공학과 ")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentName").value("컴퓨터 공학과"))
                .andExpect(jsonPath("$.source").value("ADMIN"))
                .andExpect(jsonPath("$.hidden").value(false));
        add("간호학과");
        call(get(url(schoolId)), admin, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].departmentName").value("간호학과"))
                .andExpect(jsonPath("$[1].departmentName").value("컴퓨터 공학과"));
        assertThat(jdbcTemplate.queryForObject("SELECT name_key FROM school_department WHERE school_id = ? AND department_name = '컴퓨터 공학과'",
                String.class, schoolId)).isEqualTo("컴퓨터공학");
    }

    @Test
    void 같은_학교에서_비교값이_같으면_409_다른_학교는_따로() throws Exception {
        add("컴퓨터공학과");
        call(post(url(schoolId)), admin, Map.of("departmentName", "컴퓨터공학부")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 있는 학과예요: 컴퓨터공학과"));
        call(post(url(otherSchoolId)), admin, Map.of("departmentName", "컴퓨터공학부")).andExpect(status().isCreated());
        // 간호과·간호학과는 비교값이 달라서(간호 / 간호학) 따로 들어감 — 합치기는 별칭으로 (4·5단계)
        add("간호과");
        add("간호학과");
    }

    @Test
    void 이름_바꾸기와_숨김_해제() throws Exception {
        Long id = add("경영학과");
        Long other = add("회계학과");
        call(patch(url(schoolId) + "/" + id), admin, Map.of("departmentName", "경영학부")).andExpect(status().isOk())
                .andExpect(jsonPath("$.departmentName").value("경영학부"));   // 자기 자신과 비교값이 같아도 됨
        call(patch(url(schoolId) + "/" + id), admin, Map.of("departmentName", "회계학부")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 있는 학과예요: 회계학과"));

        call(patch(url(schoolId) + "/" + other), admin, Map.of("hidden", true)).andExpect(status().isOk())
                .andExpect(jsonPath("$.hidden").value(true))
                .andExpect(jsonPath("$.departmentName").value("회계학과"));
        call(post(url(schoolId)), admin, Map.of("departmentName", "회계학 전공")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 있는 학과예요: 회계학과 (숨김)"));
        call(patch(url(schoolId) + "/" + other), admin, Map.of("hidden", false)).andExpect(jsonPath("$.hidden").value(false));
    }

    @Test
    void 이름_검사_빈칸_50자_넘음() throws Exception {
        call(post(url(schoolId)), admin, Map.of("departmentName", "   ")).andExpect(status().isBadRequest());
        call(post(url(schoolId)), admin, new HashMap<>()).andExpect(status().isBadRequest());
        call(post(url(schoolId)), admin, Map.of("departmentName", "가".repeat(51))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("학과 이름은 50자까지예요."));
        call(post(url(schoolId)), admin, Map.of("departmentName", "가".repeat(50))).andExpect(status().isCreated());
    }

    @Test
    void 다른_학교의_학과나_없는_학교는_404() throws Exception {
        Long id = add("기계공학과");
        call(patch(url(otherSchoolId) + "/" + id), admin, Map.of("hidden", true)).andExpect(status().isNotFound());
        call(get(url(-1L)), admin, null).andExpect(status().isNotFound());
        call(post(url(-1L)), admin, Map.of("departmentName", "간호학과")).andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("SELECT hidden FROM school_department WHERE school_department_id = ?", Boolean.class, id)).isFalse();
    }

    @Test
    void 응답에는_학과_정보만() throws Exception {
        add("국어국문학과");
        String res = call(get(url(schoolId)), admin, null).andReturn().getResponse().getContentAsString();
        assertThat(objectMapper.readTree(res).get(0).fieldNames()).toIterable()
                .containsExactlyInAnyOrderElementsOf(List.of("departmentId", "departmentName", "source", "hidden", "academyMajorCode", "lastSeenDate"));
    }

    @Test
    void V47_칸_길이와_새_칸() {
        String q = "SELECT CHARACTER_MAXIMUM_LENGTH FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        assertThat(jdbcTemplate.queryForObject(q, Long.class, "member", "department")).isEqualTo(50L);
        assertThat(jdbcTemplate.queryForObject(q, Long.class, "meeting_application", "department")).isEqualTo(50L);
        assertThat(jdbcTemplate.queryForObject(q, Long.class, "timetable_semester", "share_department")).isEqualTo(50L);
        assertThat(jdbcTemplate.queryForObject(q, Long.class, "meeting_application", "department_key")).isEqualTo(60L);
        assertThat(jdbcTemplate.queryForObject(q, Long.class, "school", "academy_code")).isEqualTo(20L);
        assertThat(jdbcTemplate.queryForObject("SELECT IS_NULLABLE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'member' AND COLUMN_NAME = 'department_id'",
                String.class)).isEqualTo("YES");
    }

    @Test
    void 회원_학과는_50자까지() throws Exception {
        String user = testMembers.bearer("ROLE_USER");
        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/members/my"), user, Map.of("department", "가".repeat(50)))
                .andExpect(status().isOk());
    }
}
