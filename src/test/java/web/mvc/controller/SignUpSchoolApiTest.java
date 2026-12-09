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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.crypto.EmailHasher;
import web.mvc.domain.Member;
import web.mvc.repository.MemberRepository;
import web.mvc.service.EmailSender;
import web.mvc.support.TestMembers;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U2 개선: 학교 메일로 가입하면 학교 인증까지, 가입 화면용 도메인 → 학교 이름 조회
// 2026-12-09: 학교 메일로만 가입 (코드 받기에서 일반 메일·등록 안 된 도메인·이미 인증된 학교 메일·이미 가입된 메일 거절)
@SpringBootTest(properties = {"school.lookup.per-minute=5", "school.request.ip-daily-limit=2"})
@AutoConfigureMockMvc
class SignUpSchoolApiTest {

    private static final Pattern CODE = Pattern.compile("(\\d{6})");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EmailHasher emailHasher;
    @Autowired private TestMembers testMembers;
    @MockBean private EmailSender emailSender;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE a FROM member_agreement a JOIN member m ON m.member_no = a.member_no WHERE m.email LIKE 'u2s-%'");
        jdbcTemplate.update("DELETE FROM member WHERE email LIKE 'u2s-%'");
        jdbcTemplate.update("DELETE FROM email_verification WHERE email LIKE 'u2s-%'");
        testMembers.cleanUp();
    }

    private String random() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private ResultActions signUpWith(String email) throws Exception {
        mockMvc.perform(post("/members/email-verifications").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email)))).andExpect(status().isOk());
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).send(eq(email), anyString(), text.capture(), anyString());
        Matcher m = CODE.matcher(text.getValue());
        assertThat(m.find()).isTrue();
        String token = objectMapper.readTree(mockMvc.perform(post("/members/email-verifications/verify").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "code", m.group(1)))))
                .andReturn().getResponse().getContentAsString()).get("signupToken").asText();
        Map<String, Object> body = new HashMap<>();
        body.put("id", "u2s" + random());
        body.put("pwd", "abcd1234");
        body.put("name", "s" + random().substring(0, 6));
        body.put("email", email);
        body.put("signupToken", token);
        body.put("birthDate", "2000-01-01");
        body.put("agreeTermsOfService", true);
        body.put("agreePrivacyCollection", true);
        body.put("agreeOverseasTransfer", true);
        return mockMvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    @Test
    void 학교_메일로_가입하면_학교_인증까지_된다() throws Exception {
        String email = "u2s-" + random() + "@g.shingu.ac.kr";
        signUpWith(email).andExpect(status().isCreated())
                .andExpect(jsonPath("$.schoolVerified").value(true))
                .andExpect(jsonPath("$.schoolName").value("신구대학교"));
        Member saved = memberRepository.findAll().stream().filter(x -> email.equals(x.getEmail())).findFirst().orElseThrow();
        assertThat(saved.getSchoolEmailHash()).isEqualTo(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email));
        assertThat(saved.getSchoolVerifiedDate()).isNotNull();
    }

    private ResultActions sendCode(String email) throws Exception {
        return mockMvc.perform(post("/members/email-verifications").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email))));
    }

    @Test
    void 일반_메일_등록_안_된_도메인_이미_인증된_학교_메일은_코드를_보내지_않는다() throws Exception {
        sendCode("u2s-" + random() + "@gmail.com").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("등록된 학교 메일로만 가입할 수 있어요."));
        sendCode("u2s-" + random() + "@g.shignu.ac.kr").andExpect(status().isUnprocessableEntity());       // 오타 도메인
        sendCode("u2s-" + random() + "@hanyang.ac.kr").andExpect(status().isUnprocessableEntity());        // 사용 안 하는 학교

        String email = "u2s-" + random() + "@g.shingu.ac.kr";
        Member other = testMembers.create("ROLE_USER");
        other.setSchoolEmailHash(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email));
        memberRepository.save(other);
        sendCode(email).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 다른 계정에서 인증한 학교 메일이에요."));

        verify(emailSender, never()).send(anyString(), anyString(), anyString(), anyString());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM email_verification WHERE email LIKE 'u2s-%'", Integer.class)).isZero();
    }

    @Test
    void 코드를_받은_뒤_다른_계정이_인증한_학교_메일은_가입도_막는다() throws Exception {
        String email = "u2s-" + random() + "@g.shingu.ac.kr";
        sendCode(email).andExpect(status().isOk());
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).send(eq(email), anyString(), text.capture(), anyString());
        Matcher m = CODE.matcher(text.getValue());
        assertThat(m.find()).isTrue();
        String token = objectMapper.readTree(mockMvc.perform(post("/members/email-verifications/verify").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "code", m.group(1)))))
                .andReturn().getResponse().getContentAsString()).get("signupToken").asText();

        Member other = testMembers.create("ROLE_USER");
        other.setSchoolEmailHash(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email));
        memberRepository.save(other);

        Map<String, Object> body = new HashMap<>();
        body.put("id", "u2s" + random());
        body.put("pwd", "abcd1234");
        body.put("name", "s" + random().substring(0, 6));
        body.put("email", email);
        body.put("signupToken", token);
        body.put("birthDate", "2000-01-01");
        body.put("agreeTermsOfService", true);
        body.put("agreePrivacyCollection", true);
        body.put("agreeOverseasTransfer", true);
        mockMvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isConflict());
        assertThat(memberRepository.findAll().stream().anyMatch(x -> email.equals(x.getEmail()))).isFalse();     // 가입도 취소됨
    }

    @Test
    void 가입_화면_우리_학교_추가_요청은_로그인_없이_도메인만_IP당_하루_제한() throws Exception {
        String domain = "u2signup.ac.kr";
        jdbcTemplate.update("DELETE FROM school_domain_request WHERE domain = ?", domain);
        try {
            for (int i = 0; i < 2; i++) {
                int n = i;
                mockMvc.perform(post("/schools/requests").contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("schoolEmail", "u2s-" + n + "@" + domain)))
                                .with(r -> { r.setRemoteAddr("10.9.8.1"); return r; }))
                        .andExpect(status().isOk());
            }
            // 처리 전인 같은 도메인은 1줄, 회원 없음
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM school_domain_request WHERE domain = ? AND member_no IS NULL", Integer.class, domain)).isEqualTo(1);
            mockMvc.perform(post("/schools/requests").contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("schoolEmail", "u2s-x@" + domain)))
                            .with(r -> { r.setRemoteAddr("10.9.8.1"); return r; }))
                    .andExpect(status().isTooManyRequests());
            mockMvc.perform(post("/schools/requests").contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("schoolEmail", "u2s-x@gmail.com")))
                            .with(r -> { r.setRemoteAddr("10.9.8.2"); return r; }))
                    .andExpect(status().isBadRequest());
        } finally {
            jdbcTemplate.update("DELETE FROM school_domain_request WHERE domain = ?", domain);
        }
    }

    @Test
    void 도메인으로_학교_이름만_조회_IP당_제한() throws Exception {
        mockMvc.perform(get("/schools/lookup").param("domain", "g.shingu.ac.kr").with(r -> { r.setRemoteAddr("10.9.9.1"); return r; }))
                .andExpect(status().isOk()).andExpect(jsonPath("$.schoolName").value("신구대학교"));
        mockMvc.perform(get("/schools/lookup").param("domain", "hanyang.ac.kr").with(r -> { r.setRemoteAddr("10.9.9.1"); return r; }))
                .andExpect(status().isOk()).andExpect(jsonPath("$.schoolName").doesNotExist());     // 사용 안 하는 학교
        mockMvc.perform(get("/schools/lookup").param("domain", "gmail.com").with(r -> { r.setRemoteAddr("10.9.9.1"); return r; }))
                .andExpect(jsonPath("$.schoolName").doesNotExist());
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/schools/lookup").param("domain", "x.kr").with(r -> { r.setRemoteAddr("10.9.9.1"); return r; })).andExpect(status().isOk());
        }
        mockMvc.perform(get("/schools/lookup").param("domain", "x.kr").with(r -> { r.setRemoteAddr("10.9.9.1"); return r; }))
                .andExpect(status().isTooManyRequests());
        mockMvc.perform(get("/schools/lookup").param("domain", "x.kr").with(r -> { r.setRemoteAddr("10.9.9.2"); return r; }))
                .andExpect(status().isOk());       // 다른 IP는 따로
    }
}
