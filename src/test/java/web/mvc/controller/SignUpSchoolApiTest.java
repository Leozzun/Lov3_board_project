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
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// U2 개선: 학교 메일로 가입하면 학교 인증까지, 가입 화면용 도메인 → 학교 이름 조회
@SpringBootTest(properties = "school.lookup.per-minute=5")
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

    @Test
    void 일반_메일이나_이미_다른_계정이_인증한_학교_메일은_가입만_된다() throws Exception {
        signUpWith("u2s-" + random() + "@example.com").andExpect(status().isCreated()).andExpect(jsonPath("$.schoolVerified").value(false));

        String email = "u2s-" + random() + "@g.shingu.ac.kr";
        Member other = testMembers.create("ROLE_USER");
        other.setSchoolEmailHash(emailHasher.hash(EmailHasher.SCHOOL_EMAIL, email));
        memberRepository.save(other);
        signUpWith(email).andExpect(status().isCreated()).andExpect(jsonPath("$.schoolVerified").value(false));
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
