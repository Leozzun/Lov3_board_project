package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.crypto.EmailHasher;
import web.mvc.domain.Member;
import web.mvc.repository.MemberRepository;
import web.mvc.service.EmailSender;
import web.mvc.support.TestMembers;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U2: 학교 인증 (코드 메일 흐름, 중복·차단·30일 제한, 가입 메일로 인증, 글쓰기 권한). 메일은 Mock, DB는 jpa_test
@SpringBootTest
@AutoConfigureMockMvc
class SchoolVerificationApiTest {

    private static final Pattern CODE = Pattern.compile("(\\d{6})");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EmailHasher emailHasher;
    @Autowired private PasswordEncoder passwordEncoder;
    @MockBean private EmailSender emailSender;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM board WHERE title LIKE 'u2-test-%'");
        jdbcTemplate.update("DELETE FROM email_verification WHERE email LIKE 'u2t-%'");
        jdbcTemplate.update("DELETE FROM blocked_email WHERE block_reason = 'U2_TEST'");
        jdbcTemplate.update("DELETE FROM school_department WHERE name_key = 'u47전환테스트'");
        testMembers.cleanUp();
    }

    private static String shingu() {
        return "u2t-" + UUID.randomUUID().toString().substring(0, 8) + "@g.shingu.ac.kr";
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b, String bearer, Object body) throws Exception {
        return mockMvc.perform(b.header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions sendCode(String bearer, String email) throws Exception {
        return json(post("/members/my/school/code"), bearer, Map.of("schoolEmail", email));
    }

    // 마지막으로 보낸 메일의 코드
    private String lastCode(String email) {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).send(eq(email), anyString(), text.capture(), anyString());
        Matcher m = CODE.matcher(text.getValue());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private ResultActions verifyCode(String bearer, String email, String code) throws Exception {
        return json(post("/members/my/school/verify"), bearer, Map.of("schoolEmail", email, "code", code));
    }

    @Test
    void 학교_메일로_코드를_받아_인증하면_학교가_저장되고_메일_원문은_남지_않는다() throws Exception {
        Member me = testMembers.createUnverified();
        String bearer = testMembers.bearer(me);
        String email = shingu();

        sendCode(bearer, email).andExpect(status().isOk()).andExpect(jsonPath("$.schoolName").value("신구대학교"))
                .andExpect(jsonPath("$.message").value("신구대학교 메일로 인증 코드를 보냈어요. 10분 안에 입력해 주세요."))
                .andExpect(jsonPath("$.expiresInSeconds").value(600));
        verifyCode(bearer, email, "000000").andExpect(status().isBadRequest());                    // 틀린 코드
        verifyCode(bearer, email, lastCode(email)).andExpect(status().isOk())
                .andExpect(jsonPath("$.schoolName").value("신구대학교"))
                .andExpect(jsonPath("$.verifiedDate").exists());

        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getSchool().getSchoolName()).isEqualTo("신구대학교");
        assertThat(saved.getSchoolEmailHash()).isEqualTo(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM email_verification WHERE email = ?", Integer.class, email)).isZero();
        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(jsonPath("$.schoolVerified").value(true))
                .andExpect(jsonPath("$.schoolName").value("신구대학교"));
    }

    @Test
    void 지원_안_하는_학교_형식_오류_중복_메일은_거절() throws Exception {
        String bearer = testMembers.bearer(testMembers.createUnverified());
        sendCode(bearer, "u2t-a@gmail.com").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("아직 지원하지 않는 학교예요 (gmail.com). 학교 메일이 맞는지 확인해 주세요."));
        sendCode(bearer, "u2t-a@x.g.shingu.ac.kr").andExpect(status().isUnprocessableEntity());   // 하위 도메인 (옵션 없음)
        sendCode(bearer, "not-an-email").andExpect(status().isBadRequest());

        // 다른 계정이 이미 인증한 메일
        String email = shingu();
        Member other = testMembers.create("ROLE_USER");
        other.setSchoolEmailHash(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email));
        memberRepository.save(other);
        sendCode(bearer, email).andExpect(status().isConflict());
    }

    @Test
    void 다른_학교로는_30일에_한_번_같은_학교_다른_메일은_언제든() throws Exception {
        Member me = testMembers.verifySchool(testMembers.create("ROLE_USER"), "신구대학교");
        String bearer = testMembers.bearer(me);
        // U4-7: 목록에서 고른 학과 (학교를 바꾸면 id만 지움, 같은 학교 다시 인증은 그대로)
        Long shinguId = jdbcTemplate.queryForObject("SELECT school_id FROM school WHERE school_name = '신구대학교'", Long.class);
        jdbcTemplate.update("INSERT INTO school_department (school_id, department_name, name_key, source, hidden, reg_date, mod_date) "
                + "VALUES (?, 'U47전환테스트과', 'u47전환테스트', 'ADMIN', 0, NOW(6), NOW(6))", shinguId);
        Long deptId = jdbcTemplate.queryForObject("SELECT school_department_id FROM school_department WHERE name_key = 'u47전환테스트'", Long.class);
        me = memberRepository.findById(me.getMemberNo()).orElseThrow();
        me.setDepartment("U47전환테스트과");
        me.setDepartmentId(deptId);
        memberRepository.save(me);

        sendCode(bearer, "u2t-" + UUID.randomUUID().toString().substring(0, 8) + "@snu.ac.kr").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("학교는 30일에 한 번 바꿀 수 있어요.")));

        String email = shingu();      // 같은 학교 다른 메일 → 메일 해시만 바뀜, 인증 시각 그대로
        LocalDateTime before = memberRepository.findById(me.getMemberNo()).orElseThrow().getSchoolVerifiedDate();
        sendCode(bearer, email).andExpect(status().isOk());
        verifyCode(bearer, email, lastCode(email)).andExpect(status().isOk());
        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getSchoolEmailHash()).isEqualTo(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email));
        assertThat(saved.getSchoolVerifiedDate()).isEqualToIgnoringNanos(before);
        assertThat(saved.getDepartmentId()).isEqualTo(deptId);

        // 31일이 지나면 다른 학교로 바꿀 수 있음
        saved.setSchoolVerifiedDate(LocalDateTime.now().minusDays(31));
        memberRepository.save(saved);
        String snu = "u2t-" + UUID.randomUUID().toString().substring(0, 8) + "@snu.ac.kr";
        sendCode(bearer, snu).andExpect(status().isOk()).andExpect(jsonPath("$.schoolName").value("서울대학교"));
        verifyCode(bearer, snu, lastCode(snu)).andExpect(jsonPath("$.schoolName").value("서울대학교"));
        Member moved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(moved.getDepartmentId()).isNull();
        assertThat(moved.getDepartment()).isEqualTo("U47전환테스트과");
        jdbcTemplate.update("DELETE FROM school_department WHERE name_key = 'u47전환테스트'");
    }

    @Test
    void 가입_이메일이_학교_메일이면_한_번에_인증() throws Exception {
        Member me = testMembers.createUnverified();
        String email = shingu();
        me.setEmail(email);
        memberRepository.save(me);
        String bearer = testMembers.bearer(me);

        mockMvc.perform(get("/members/my/school").header("Authorization", bearer))
                .andExpect(jsonPath("$.schoolId").doesNotExist())
                .andExpect(jsonPath("$.signupEmailSchoolName").value("신구대학교"));
        mockMvc.perform(post("/members/my/school/signup-email").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schoolName").value("신구대학교"))
                .andExpect(jsonPath("$.signupEmailSchoolName").doesNotExist());      // 이미 그 메일로 인증함

        // 학교 메일이 아닌 가입 이메일은 거절
        Member nonSchool = testMembers.createUnverified();
        nonSchool.setEmail("u2t-" + UUID.randomUUID().toString().substring(0, 8) + "@lov3-test.example");
        memberRepository.save(nonSchool);
        String other = testMembers.bearer(nonSchool);
        mockMvc.perform(post("/members/my/school/signup-email").header("Authorization", other)).andExpect(status().isBadRequest());
    }

    @Test
    void 글쓰기_수정은_학교_인증_후_관리자는_예외() throws Exception {
        Map<String, String> body = Map.of("title", "u2-test-글", "content", "내용");
        json(post("/boards"), testMembers.bearer(testMembers.createUnverified()), body).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("학교 인증을 먼저 해 주세요."));

        Member verified = testMembers.verifySchool(testMembers.create("ROLE_USER"), "신구대학교");
        String bearer = testMembers.bearer(verified);
        Long boardId = objectMapper.readTree(json(post("/boards"), bearer, body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("boardId").asLong();

        // 학교 인증이 풀린 상태(예: 관리자가 정리)면 수정도 막힘
        verified.setSchool(null);
        memberRepository.save(verified);
        json(put("/boards/" + boardId), bearer, Map.of("title", "u2-test-수정", "content", "c")).andExpect(status().isForbidden());

        json(post("/boards"), testMembers.bearer("ROLE_ADMIN"), body).andExpect(status().isCreated());
        // 학교 메일로만 가입 (2026-12-09): 인증 전 계정은 읽기도 막힘 (학교 인증·내 정보만)
        String unverified = testMembers.bearer(testMembers.createUnverified());
        mockMvc.perform(get("/boards").header("Authorization", unverified)).andExpect(status().isForbidden());
        mockMvc.perform(get("/members/my").header("Authorization", unverified)).andExpect(status().isOk());
        mockMvc.perform(get("/members/my/school").header("Authorization", unverified)).andExpect(status().isOk());
    }

    @Test
    void 정지_상태로_탈퇴하면_학교_메일도_차단되고_학과는_엄격_검사() throws Exception {
        Member me = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        String email = shingu();
        me.setSchoolEmailHash(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email));
        me.setStatus(Member.STATUS_SUSPENDED);
        me.setStatusReason("U2_TEST");
        memberRepository.save(me);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/admin/members/" + me.getMemberNo())
                .header("Authorization", testMembers.bearer("ROLE_ADMIN"))).andExpect(status().isNoContent());

        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getSchoolEmailHash()).isNull();
        assertThat(saved.getSchool()).isNull();
        clearInvocations(emailSender);
        sendCode(testMembers.bearer(testMembers.createUnverified()), email).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("인증할 수 없는 학교 메일이에요."));

        String bearer = testMembers.bearer("ROLE_USER");
        json(put("/members/my"), bearer, Map.of("department", "  컴퓨터공학과 ")).andExpect(status().isOk()).andExpect(jsonPath("$.department").value("컴퓨터공학과"));
        json(put("/members/my"), bearer, Map.of("department", "카톡 abc_123")).andExpect(status().isBadRequest());
        json(put("/members/my"), bearer, Map.of("department", "가".repeat(51))).andExpect(status().isBadRequest());
    }

    @Test
    void 지원_안_하는_학교는_추가_요청_도메인만_회원당_1번() throws Exception {
        jdbcTemplate.update("DELETE FROM school_domain_request WHERE domain = 'u2req.ac.kr'");
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        String domain = "u2req.ac.kr";
        for (int i = 0; i < 2; i++) {
            json(post("/members/my/school/requests"), bearer, Map.of("schoolEmail", "u2t-" + i + "@U2REQ.ac.kr")).andExpect(status().isOk());
        }
        json(post("/members/my/school/requests"), testMembers.bearer("ROLE_USER"), Map.of("schoolEmail", "u2t-x@u2req.ac.kr")).andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM school_domain_request WHERE domain = ?", Integer.class, domain)).isEqualTo(2);
        // 메일 원문은 어디에도 남지 않음
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM school_domain_request WHERE domain LIKE '%@%'", Integer.class)).isZero();

        json(post("/members/my/school/requests"), bearer, Map.of("schoolEmail", "u2t-a@gmail.com")).andExpect(status().isBadRequest());
        json(post("/members/my/school/requests"), bearer, Map.of("schoolEmail", "u2t-a@g.shingu.ac.kr")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이미 인증할 수 있는 학교예요. 인증 코드를 받아 주세요."));
        jdbcTemplate.update("DELETE FROM school_domain_request WHERE domain = ?", domain);
    }

    @Test
    void 공개_프로필_배지는_학교_인증_여부와_학교_이름() throws Exception {
        Member writer = testMembers.verifySchool(testMembers.create("ROLE_USER"), "신구대학교");
        Long boardId = objectMapper.readTree(json(post("/boards"), testMembers.bearer(writer), Map.of("title", "u2-test-배지", "content", "c"))
                .andReturn().getResponse().getContentAsString()).get("boardId").asLong();
        mockMvc.perform(get("/boards/" + boardId).header("Authorization", testMembers.bearer("ROLE_USER")))
                .andExpect(jsonPath("$.member.verified").value(true))
                .andExpect(jsonPath("$.member.schoolName").value("신구대학교"));

        Member admin = testMembers.create("ROLE_ADMIN");      // 학교 인증 없는 작성자 → 배지 없음
        Long adminBoard = objectMapper.readTree(json(post("/boards"), testMembers.bearer(admin), Map.of("title", "u2-test-배지2", "content", "c"))
                .andReturn().getResponse().getContentAsString()).get("boardId").asLong();
        mockMvc.perform(get("/boards/" + adminBoard).header("Authorization", testMembers.bearer("ROLE_USER")))
                .andExpect(jsonPath("$.member.verified").value(false))
                .andExpect(jsonPath("$.member.schoolName").doesNotExist());
    }
}
