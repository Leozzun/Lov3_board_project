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
import web.mvc.repository.MemberRepository;
import web.mvc.service.DepartmentKeyService;
import web.mvc.service.EmailSender;
import web.mvc.service.impl.MeetingDepartmentKeyScheduler;
import web.mvc.support.MeetingFixtures;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U4-7 4단계: 학과 비교값(목록 번호 → 합치기 → 목록 이름 → 기존 규칙)으로 과팅을 묶음. 학과는 관리자가 넣은 것으로 (V48 전)
@SpringBootTest
@AutoConfigureMockMvc
class MeetingDepartmentKeyTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime WED = LocalDateTime.of(2026, 12, 16, 10, 0);
    private static final LocalDateTime FRI = LocalDateTime.of(2026, 12, 25, 18, 0);
    private static final String SCHOOL = "신구대학교";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MeetingFixtures fx;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DepartmentKeyService departmentKeyService;
    @Autowired private MeetingDepartmentKeyScheduler scheduler;
    @MockBean private EmailSender emailSender;
    @MockBean private Clock clock;

    @BeforeEach
    void setUp() {
        Instant now = WED.atZone(ZONE).toInstant();
        given(clock.getZone()).willReturn(ZONE);
        given(clock.instant()).willReturn(now);
        cleanUp();
    }

    @AfterEach
    void cleanUp() {
        fx.cleanUp();
        jdbcTemplate.update("DELETE FROM school_department_alias WHERE alias_key LIKE 'u47%'");
        jdbcTemplate.update("DELETE FROM school_department WHERE name_key LIKE 'u47%'");
    }

    private ResultActions apply(Member m, Long meetingId) throws Exception {
        return mockMvc.perform(post("/meetings/" + meetingId + "/applications").header("Authorization", testMembers.bearer(m)));
    }

    private JsonNode read(ResultActions r) throws Exception {
        return objectMapper.readTree(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private Long addDepartment(String name) throws Exception {
        return read(mockMvc.perform(post("/admin/schools/" + fx.schoolId(SCHOOL) + "/departments").header("Authorization", testMembers.bearer("ROLE_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("departmentName", name))))
                .andExpect(status().isCreated())).get("departmentId").asLong();
    }

    private ResultActions merge(Long into, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/admin/schools/" + fx.schoolId(SCHOOL) + "/departments/" + into + "/merge").header("Authorization", testMembers.bearer("ROLE_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private Member picked(String gender, Long departmentId, String name) {
        Member m = fx.applicant(SCHOOL, gender, name);
        m.setDepartmentId(departmentId);
        return memberRepository.save(m);
    }

    private String keyOf(Member m) {
        return jdbcTemplate.queryForObject("SELECT department_key FROM meeting_application WHERE member_no = ?", String.class, m.getMemberNo());
    }

    @Test
    void 비교값_순서_목록_번호_합치기_목록_이름_기존_규칙() throws Exception {
        Long school = fx.schoolId(SCHOOL);
        Long nursing = addDepartment("U47간호학과");
        assertThat(departmentKeyService.keyOf(school, nursing, "U47간호학과")).isEqualTo("d " + nursing);
        assertThat(departmentKeyService.keyOf(school, null, " u47간호학과 ")).isEqualTo("d " + nursing);       // 직접 입력해도 목록 이름과 같으면 같은 과
        assertThat(departmentKeyService.keyOf(school, null, "U47간호과")).isEqualTo("u47간호");                  // 목록에 없으면 기존 규칙
        assertThat(departmentKeyService.keyOf(school, null, "U47컴퓨터공학과")).isEqualTo(departmentKeyService.keyOf(school, null, "U47컴퓨터공학부"));
        assertThat(departmentKeyService.keyOf(fx.schoolId("서울대학교"), nursing, "U47간호학과")).isEqualTo("u47간호학");   // 다른 학교 번호는 안 씀
        assertThat(departmentKeyService.keyOf(school, null, "  ")).isNull();

        merge(nursing, Map.of("mergeName", "U47간호과")).andExpect(status().isOk());
        assertThat(departmentKeyService.keyOf(school, null, "U47간호과")).isEqualTo("d " + nursing);

        // 목록의 다른 학과를 합치면 그 학과는 숨기고, 그 번호로 고른 회원도 합친 쪽
        Long old = addDepartment("U47옛간호학과");
        merge(nursing, Map.of("mergeDepartmentId", old)).andExpect(status().isOk());
        assertThat(departmentKeyService.keyOf(school, old, "U47옛간호학과")).isEqualTo("d " + nursing);
        assertThat(jdbcTemplate.queryForObject("SELECT hidden FROM school_department WHERE school_department_id = ?", Boolean.class, old)).isTrue();
        // 합쳐진 학과로는 다시 합칠 수 없음, 자기 자신도 안 됨
        merge(old, Map.of("mergeName", "U47다른과")).andExpect(status().isBadRequest());
        merge(nursing, Map.of("mergeName", "U47간호학과")).andExpect(status().isBadRequest());
        merge(nursing, Map.of("mergeName", " ")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/admin/schools/" + school + "/departments/" + nursing + "/merge").header("Authorization", testMembers.bearer("ROLE_USER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"mergeName\":\"x\"}")).andExpect(status().isForbidden());
    }

    @Test
    void 컴퓨터공학과와_컴퓨터공학부는_같은_과로_묶여_매칭() throws Exception {
        Long id = fx.openMeeting("DEPT", 2, List.of(SCHOOL), FRI, null);
        Member m1 = fx.applicant(SCHOOL, "MALE", "U47컴퓨터공학과");
        Member m2 = fx.applicant(SCHOOL, "MALE", "U47컴퓨터공학부");
        apply(m1, id); apply(m2, id);
        apply(fx.applicant(SCHOOL, "FEMALE", "U47경영학과"), id);
        JsonNode res = read(apply(fx.applicant(SCHOOL, "FEMALE", "U47경영학부"), id).andExpect(status().isCreated()));
        assertThat(res.get("status").asText()).isEqualTo("MATCHED");
        assertThat(keyOf(m1)).isEqualTo(keyOf(m2)).isEqualTo("u47컴퓨터공학");
        // 관리자 화면용 팀 이름은 학과 이름
        assertThat(jdbcTemplate.queryForList("SELECT team_a_key FROM meeting_match WHERE meeting_id = ?", String.class, id)).containsExactly("U47컴퓨터공학과");
    }

    @Test
    void 간호과와_간호학과는_합친_뒤_같은_과_짝_찾는_중인_신청도_다시_계산() throws Exception {
        Long id = fx.openMeeting("DEPT", 2, List.of(SCHOOL), FRI, null);
        Long nursing = addDepartment("U47간호학과");
        Member a = picked("FEMALE", nursing, "U47간호학과");
        Member b = fx.applicant(SCHOOL, "FEMALE", "U47간호과");                        // 직접 입력
        apply(a, id); apply(b, id);
        apply(fx.applicant(SCHOOL, "MALE", "U47기계과"), id);
        assertThat(keyOf(a)).isEqualTo("d " + nursing);
        assertThat(keyOf(b)).isEqualTo("u47간호");

        // 합치기 전 인원: 두 그룹 (1명씩이라 이름 없이 합친 숫자)
        mockMvc.perform(get("/meetings/" + id + "/stats").header("Authorization", testMembers.bearer(a)))
                .andExpect(jsonPath("$.myGroup").value("U47간호학과")).andExpect(jsonPath("$.otherCount").value(2));

        merge(nursing, Map.of("mergeName", "U47간호과")).andExpect(status().isOk());
        assertThat(keyOf(b)).isEqualTo("d " + nursing);                                 // 짝 찾는 중인 신청도 바로 바뀜

        JsonNode res = read(apply(fx.applicant(SCHOOL, "MALE", "U47기계과"), id).andExpect(status().isCreated()));
        assertThat(res.get("status").asText()).isEqualTo("MATCHED");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_application WHERE meeting_id = ? AND status = 'MATCHED'", Integer.class, id)).isEqualTo(4);
    }

    @Test
    void 배포_때_비교값이_빈_대기_신청만_채우고_매칭도_동작_끝난_매칭은_그대로() throws Exception {
        Long done = fx.openMeeting("DEPT", 2, List.of(SCHOOL), FRI, null);
        Member d1 = fx.applicant(SCHOOL, "MALE", "U47전기과");
        apply(d1, done); apply(fx.applicant(SCHOOL, "MALE", "U47전기과"), done);
        apply(fx.applicant(SCHOOL, "FEMALE", "U47유아교육과"), done); apply(fx.applicant(SCHOOL, "FEMALE", "U47유아교육과"), done);

        Long id = done;                                                                // 같은 모임의 다음 짝
        Member w1 = fx.applicant(SCHOOL, "MALE", "U47컴퓨터공학과");
        Member w2 = fx.applicant(SCHOOL, "MALE", "U47컴퓨터공학부");
        Member w3 = fx.applicant(SCHOOL, "FEMALE", "U47경영과");
        apply(w1, id); apply(w2, id); apply(w3, id);
        // V47 전 신청처럼: 비교값 비우기 (끝난 매칭도)
        jdbcTemplate.update("UPDATE meeting_application SET department_key = NULL WHERE meeting_id = ?", id);

        scheduler.onStart();
        assertThat(keyOf(w1)).isEqualTo("u47컴퓨터공학");
        assertThat(keyOf(w2)).isEqualTo("u47컴퓨터공학");
        assertThat(keyOf(w3)).isEqualTo("u47경영");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM meeting_application WHERE status = 'MATCHED' AND department_key IS NOT NULL", Integer.class)).isZero();

        JsonNode res = read(apply(fx.applicant(SCHOOL, "FEMALE", "U47경영과"), id).andExpect(status().isCreated()));
        assertThat(res.get("status").asText()).isEqualTo("MATCHED");
    }

    @Test
    void 비교값이_비어_있어도_매칭은_그_자리에서_계산() throws Exception {
        Long id = fx.openMeeting("DEPT", 2, List.of(SCHOOL), FRI, null);
        apply(fx.applicant(SCHOOL, "MALE", "U47컴퓨터공학과"), id);
        apply(fx.applicant(SCHOOL, "MALE", "U47컴퓨터공학부"), id);
        apply(fx.applicant(SCHOOL, "FEMALE", "U47경영과"), id);
        jdbcTemplate.update("UPDATE meeting_application SET department_key = NULL WHERE meeting_id = ?", id);
        JsonNode res = read(apply(fx.applicant(SCHOOL, "FEMALE", "U47경영과"), id).andExpect(status().isCreated()));
        assertThat(res.get("status").asText()).isEqualTo("MATCHED");
    }
}
