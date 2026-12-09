package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.EmailVerification;
import web.mvc.domain.Member;
import web.mvc.domain.MemberAgreement;
import web.mvc.repository.EmailVerificationRepository;
import web.mvc.repository.MemberAgreementRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.RegionRepository;
import web.mvc.service.EmailSender;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 회원가입 API (로컬 MySQL, 메일·시계는 Mock)
 * 이메일 인증 → 가입 토큰 → 가입 흐름 전체를 API로 확인. 만든 회원·인증 데이터는 @AfterEach에서 지움
 */
@SpringBootTest(properties = "member.check-id.per-minute=3")
@AutoConfigureMockMvc
class SignUpApiTest {

    private static final String DOMAIN = "@g.shingu.ac.kr";
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final Pattern CODE = Pattern.compile("(\\d{6})");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private RegionRepository regionRepository;

    @Autowired
    private MemberAgreementRepository memberAgreementRepository;

    @Autowired
    private EmailVerificationRepository emailVerificationRepository;

    @MockBean
    private EmailSender emailSender;

    @MockBean
    private Clock clock;

    private LocalDateTime now;

    @BeforeEach
    void setUp() {
        given(clock.getZone()).willReturn(ZONE);
        at(LocalDateTime.of(2026, 12, 6, 12, 0));
    }

    @AfterEach
    void cleanUp() {
        for (Member member : memberRepository.findAll()) {
            if (member.getEmail() != null && member.getEmail().endsWith(DOMAIN)) {
                memberAgreementRepository.deleteAll(memberAgreementRepository.findByMember_MemberNo(member.getMemberNo()));
                memberRepository.delete(member);
            }
        }
        emailVerificationRepository.deleteAll(emailVerificationRepository.findAll().stream()
                .filter(v -> v.getEmail().endsWith(DOMAIN)).toList());
    }

    private void at(LocalDateTime time) {
        now = time;
        given(clock.instant()).willReturn(time.atZone(ZONE).toInstant());
    }

    private String random(int length) {
        return UUID.randomUUID().toString().replace("-", "").substring(0, length);
    }

    private String newEmail() {
        return "it-" + random(8) + DOMAIN;
    }

    // 이메일 인증을 API로 끝내고 가입 토큰을 받음
    private String verifiedToken(String email) throws Exception {
        mockMvc.perform(post("/members/email-verifications").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isOk());

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).send(anyString(), anyString(), text.capture(), anyString());
        Matcher m = CODE.matcher(text.getValue());
        assertThat(m.find()).isTrue();

        String body = mockMvc.perform(post("/members/email-verifications/verify").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "code", m.group(1)))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("signupToken").asText();
    }

    // 정상 가입 요청 (테스트마다 필요한 값만 바꿔서 사용)
    private Map<String, Object> validRequest(String email, String token) {
        Map<String, Object> body = new HashMap<>();
        body.put("id", "it" + random(8));
        body.put("pwd", "abcd1234");
        body.put("email", email);
        body.put("signupToken", token);
        body.put("agreeAge14", true);
        body.put("agreeTermsOfService", true);
        body.put("agreePrivacyCollection", true);
        body.put("agreeOverseasTransfer", true);
        return body;
    }

    private ResultActions signUp(Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private EmailVerification latestVerification(String email) {
        return emailVerificationRepository.findFirstByEmailOrderByVerificationIdDesc(email).orElseThrow();
    }

    @Test
    void 가입하면_회원과_약관_동의_4건이_저장되고_토큰은_사용_처리된다() throws Exception {
        String email = newEmail();
        String token = verifiedToken(email);
        Map<String, Object> body = validRequest(email, token);

        signUp(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.name").doesNotExist())     // 닉네임·성별은 가입 후 온보딩, 생년월일은 과팅 첫 참여 때
                .andExpect(jsonPath("$.gender").doesNotExist())
                .andExpect(jsonPath("$.onboardingSteps[0]").value("NAME"))
                .andExpect(jsonPath("$.onboardingSteps[1]").value("GENDER"))
                .andExpect(jsonPath("$.onboardingSteps.length()").value(2))
                .andExpect(jsonPath("$.birthDate").doesNotExist());

        Member member = memberRepository.findById((String) body.get("id")).orElseThrow();
        assertThat(member.getPwd()).isNotEqualTo("abcd1234");
        assertThat(member.getName()).isNull();
        assertThat(member.getBirthDate()).isNull();

        List<MemberAgreement> agreements = memberAgreementRepository.findByMember_MemberNo(member.getMemberNo());
        assertThat(agreements).extracting(MemberAgreement::getAgreementType)
                .containsExactlyInAnyOrder(MemberAgreement.TERMS_OF_SERVICE, MemberAgreement.PRIVACY_COLLECTION,
                        MemberAgreement.OVERSEAS_TRANSFER, MemberAgreement.AGE_14);
        assertThat(agreements).allSatisfy(a -> {
            assertThat(a.getAgreementVersion()).isEqualTo("v1");
            assertThat(a.getAgreeDate()).isEqualTo(now);
        });

        assertThat(latestVerification(email).getTokenUsedDate()).isEqualTo(now);
    }

    @Test
    void 이메일은_소문자_공백제거로_정규화해서_비교한다() throws Exception {
        String email = newEmail();
        String token = verifiedToken("  " + email.toUpperCase() + " ");

        signUp(validRequest(" " + email.toUpperCase(), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void 토큰이_없거나_틀리면_거부() throws Exception {
        String email = newEmail();
        verifiedToken(email);

        signUp(validRequest(email, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이메일 인증을 먼저 완료해 주세요."));
        signUp(validRequest(email, "wrong-token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이메일 인증 정보가 올바르지 않아요. 다시 인증해 주세요."));
    }

    @Test
    void 다른_이메일의_토큰은_거부() throws Exception {
        String emailA = newEmail();
        String tokenA = verifiedToken(emailA);
        at(now.plusMinutes(2));
        String emailB = newEmail();

        // B 이메일 + A의 토큰 → 남이 인증해둔 토큰으로 다른 이메일 가입 불가
        signUp(validRequest(emailB, tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이메일 인증 정보가 올바르지 않아요. 다시 인증해 주세요."));
        assertThat(latestVerification(emailA).getTokenUsedDate()).isNull();
    }

    @Test
    void 사용한_토큰은_다시_쓸_수_없다() throws Exception {
        String email = newEmail();
        String token = verifiedToken(email);
        signUp(validRequest(email, token)).andExpect(status().isCreated());

        signUp(validRequest(email, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이미 가입에 사용한 인증이에요. 다시 인증해 주세요."));
    }

    @Test
    void 인증_후_30분이_지나면_거부() throws Exception {
        String email = newEmail();
        String token = verifiedToken(email);

        at(now.plusMinutes(30));
        signUp(validRequest(email, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이메일 인증 후 30분이 지났어요. 다시 인증해 주세요."));
    }

    @Test
    void 이미_가입된_이메일은_가입_단계에서_거부하고_토큰은_사용되지_않는다() throws Exception {
        // 보통은 코드 받기에서 409로 막힘. 코드를 받은 사이에 같은 메일로 가입된 경우도 가입 단계에서 다시 막음
        String email = newEmail();
        String token = verifiedToken(email);
        Member existing = new Member();
        existing.setId("it" + random(8));
        existing.setPwd("x");
        existing.setName("t" + random(6));
        existing.setEmail(email);
        existing.setRole("ROLE_USER");
        memberRepository.save(existing);

        signUp(validRequest(email, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이미 가입된 이메일이에요. 로그인하거나 다른 이메일을 사용해 주세요."));

        // 실패하면 트랜잭션이 롤백되어 토큰 사용 처리도 취소됨
        assertThat(latestVerification(email).getTokenUsedDate()).isNull();
    }

    @Test
    void 만_14세_이상_확인을_체크하지_않으면_거부() throws Exception {
        String email = newEmail();
        String token = verifiedToken(email);

        Map<String, Object> body = validRequest(email, token);
        body.put("agreeAge14", false);
        signUp(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("만 14세 이상만 가입할 수 있어요."));
        body.remove("agreeAge14");
        signUp(body).andExpect(status().isBadRequest());

        // 입력 검사에서 실패하면 토큰은 그대로 → 체크하고 다시 가입
        body.put("agreeAge14", true);
        signUp(body).andExpect(status().isCreated());
    }

    @Test
    void 입력값_검사() throws Exception {
        String email = newEmail();
        String token = verifiedToken(email);

        Object[][] cases = {
                {"pwd", "abc123", "비밀번호는 8~64자로, 영문과 숫자를 모두 포함해 주세요. (공백·한글 제외)"},
                {"pwd", "abcdefgh", "비밀번호는 8~64자로, 영문과 숫자를 모두 포함해 주세요. (공백·한글 제외)"},
                {"pwd", "12345678", "비밀번호는 8~64자로, 영문과 숫자를 모두 포함해 주세요. (공백·한글 제외)"},
                {"pwd", "a1" + "x".repeat(63), "비밀번호는 8~64자로, 영문과 숫자를 모두 포함해 주세요. (공백·한글 제외)"},
                {"pwd", "비밀번호abc123", "비밀번호는 8~64자로, 영문과 숫자를 모두 포함해 주세요. (공백·한글 제외)"},
                {"id", "abc", "아이디는 영문 소문자·숫자·밑줄(_)로 4~20자예요."},
                {"id", "Abcd1234", "아이디는 영문 소문자·숫자·밑줄(_)로 4~20자예요."},
                {"id", "abcd-1234", "아이디는 영문 소문자·숫자·밑줄(_)로 4~20자예요."},
                {"id", "a".repeat(21), "아이디는 영문 소문자·숫자·밑줄(_)로 4~20자예요."},
                {"agreeOverseasTransfer", false, "필수 약관에 모두 동의해 주세요."},
                {"agreeTermsOfService", null, "필수 약관에 모두 동의해 주세요."},
        };
        for (Object[] c : cases) {
            Map<String, Object> body = validRequest(email, token);
            body.put((String) c[0], c[1]);
            signUp(body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value((String) c[2]));
        }

        // 위 실패들로 토큰이 소모되지 않았는지: 마지막에 정상 가입 성공
        Map<String, Object> ok = validRequest(email, token);
        ok.put("pwd", "a1" + "x".repeat(62));   // 64자 경계
        signUp(ok).andExpect(status().isCreated());
    }

    @Test
    void 아이디_사용_가능_여부는_형식까지_보고_IP당_분당_제한() throws Exception {
        String ip = "10.7.7." + (1 + (int) (Math.random() * 250));
        mockMvc.perform(get("/members/check").param("id", "free_" + random(8)).with(r -> { r.setRemoteAddr(ip); return r; }))
                .andExpect(status().isOk()).andExpect(content().string("true"));
        mockMvc.perform(get("/members/check").param("id", "No-Upper").with(r -> { r.setRemoteAddr(ip); return r; }))
                .andExpect(content().string("false"));                                  // 형식 오류
        mockMvc.perform(get("/members/check").param("id", "withdrawn_x1").with(r -> { r.setRemoteAddr(ip); return r; }))
                .andExpect(content().string("false"));                                  // 예약
        mockMvc.perform(get("/members/check").param("id", "x1x1").with(r -> { r.setRemoteAddr(ip); return r; }))
                .andExpect(status().isTooManyRequests());                               // 테스트 설정: 분당 3번
    }
}
