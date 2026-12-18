package web.mvc.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.EmailVerification;
import web.mvc.domain.Member;
import web.mvc.repository.EmailVerificationRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.service.EmailSender;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 이메일 인증 API (로컬 MySQL 사용, 메일·시계는 Mock)
 * 시도 횟수가 실제로 커밋되는지 보려고 테스트에 @Transactional을 쓰지 않고, 만든 데이터는 @AfterEach에서 지움
 * IP 제한은 설정값대로 동작하는지 보려고 작은 값(1시간 3번, 24시간 5번)으로 덮어씀
 */
@SpringBootTest(properties = {"email-verification.ip-hourly-limit=3", "email-verification.ip-daily-limit=5"})
@AutoConfigureMockMvc
class EmailVerificationApiTest {

    private static final String DOMAIN = "@g.shingu.ac.kr";
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final Pattern CODE = Pattern.compile("(\\d{6})");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmailVerificationRepository emailVerificationRepository;

    @Autowired
    private MemberRepository memberRepository;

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
        emailVerificationRepository.deleteAll(emailVerificationRepository.findAll().stream()
                .filter(v -> v.getEmail().endsWith(DOMAIN)).toList());
    }

    private void at(LocalDateTime time) {
        now = time;
        given(clock.instant()).willReturn(time.atZone(ZONE).toInstant());
    }

    private String newEmail() {
        return "it-" + UUID.randomUUID().toString().substring(0, 8) + DOMAIN;
    }

    private String publicIp() {
        return "203.0.113." + (1 + (int) (Math.random() * 250));
    }

    private ResultActions send(String email, String ip) throws Exception {
        return mockMvc.perform(post("/members/email-verifications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                }));
    }

    private ResultActions verifyCode(String email, String code) throws Exception {
        return mockMvc.perform(post("/members/email-verifications/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}"));
    }

    // 가장 최근에 보낸 메일 본문에서 코드 추출
    private String lastSentCode() {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).send(anyString(), anyString(), text.capture(), anyString());
        Matcher m = CODE.matcher(text.getValue());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private String wrongCode(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    private EmailVerification latest(String email) {
        return emailVerificationRepository.findFirstByEmailOrderByVerificationIdDesc(email).orElseThrow();
    }

    @Test
    void 발송하면_코드는_해시로만_저장되고_이메일은_소문자로_통일() throws Exception {
        String email = newEmail();

        send("  " + email.toUpperCase() + " ", publicIp())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("인증 코드를 보냈어요. 10분 안에 입력해 주세요."))
                .andExpect(jsonPath("$.expiresInSeconds").value(600));

        verify(emailSender).send(eq(email), anyString(), anyString(), anyString());
        String code = lastSentCode();
        EmailVerification saved = latest(email);
        assertThat(saved.getCodeHash()).hasSize(64).doesNotContain(code);
        assertThat(saved.getExpireDate()).isEqualTo(now.plusMinutes(10));
    }

    @Test
    void 같은_이메일은_1분_안에_다시_받을_수_없다() throws Exception {
        String email = newEmail();
        send(email, publicIp()).andExpect(status().isOk());

        at(now.plusSeconds(59));
        send(email, publicIp())
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").value("TOO_MANY_REQUESTS"));

        at(now.plusSeconds(2));
        send(email, publicIp()).andExpect(status().isOk());
    }

    @Test
    void 같은_이메일은_24시간에_5번까지() throws Exception {
        String email = newEmail();
        for (int i = 0; i < 5; i++) {
            send(email, publicIp()).andExpect(status().isOk());
            at(now.plusMinutes(2));
        }

        send(email, publicIp())
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("이 이메일로는 오늘 더 이상 인증 코드를 받을 수 없어요. 내일 다시 시도해 주세요."));

        at(now.plusDays(1));
        send(email, publicIp()).andExpect(status().isOk());
    }

    @Test
    void 같은_IP는_이메일을_바꿔도_설정한_1시간_횟수까지() throws Exception {
        String ip = publicIp();
        for (int i = 0; i < 3; i++) {
            send(newEmail(), ip).andExpect(status().isOk());
        }

        send(newEmail(), ip)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("인증 코드 요청이 너무 많아요. 잠시 후 다시 시도해 주세요."));

        // 다른 IP는 영향 없음
        send(newEmail(), "198.51.100.7").andExpect(status().isOk());
    }

    @Test
    void 같은_IP는_설정한_24시간_횟수까지() throws Exception {
        String ip = publicIp();
        for (int i = 0; i < 5; i++) {
            send(newEmail(), ip).andExpect(status().isOk());
            at(now.plusMinutes(25));   // 1시간 제한(3번)에는 걸리지 않게 간격을 둠
        }

        send(newEmail(), ip).andExpect(status().isTooManyRequests());
    }

    @Test
    void 내부망_IP는_진짜_사용자_IP가_아니므로_IP_제한을_건너뛴다() throws Exception {
        for (int i = 0; i < 6; i++) {   // 1시간·24시간 제한보다 많이
            send(newEmail(), "172.18.0.3").andExpect(status().isOk());
        }
    }

    @Test
    void 이미_가입된_이메일은_코드를_보내지_않는다() throws Exception {
        String email = newEmail();
        Member member = new Member();
        member.setId("it" + UUID.randomUUID().toString().substring(0, 8));
        member.setPwd("x");
        member.setName("가입자");
        member.setEmail(email);
        member.setRole("ROLE_USER");
        memberRepository.save(member);
        try {
            send(email, publicIp())
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("이미 가입된 이메일이에요. 로그인해 주세요."));
            verify(emailSender, never()).send(anyString(), anyString(), anyString(), anyString());
            assertThat(emailVerificationRepository.findFirstByEmailOrderByVerificationIdDesc(email)).isEmpty();
        } finally {
            memberRepository.delete(member);
        }
    }

    @Test
    void 맞는_코드면_인증되고_같은_코드는_다시_쓸_수_없다() throws Exception {
        String email = newEmail();
        send(email, publicIp());
        String code = lastSentCode();

        String body = verifyCode(email, code)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("이메일 인증이 완료됐어요."))
                .andExpect(jsonPath("$.signupToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        assertThat(latest(email).getVerifiedDate()).isEqualTo(now);

        // 가입 토큰은 DB에 해시로만 저장
        String token = body.replaceAll(".*\"signupToken\":\"([^\"]+)\".*", "$1");
        assertThat(latest(email).getSignupTokenHash()).hasSize(64).isNotEqualTo(token);

        verifyCode(email, code).andExpect(status().isBadRequest());
    }

    @Test
    void 틀린_코드는_5번까지이고_횟수는_DB에_저장된다() throws Exception {
        String email = newEmail();
        send(email, publicIp());
        String code = lastSentCode();

        for (int left = 4; left >= 1; left--) {
            verifyCode(email, wrongCode(code))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("인증 코드가 올바르지 않아요. (남은 횟수 " + left + "번)"));
        }
        verifyCode(email, wrongCode(code))
                .andExpect(jsonPath("$.message").value("입력 횟수를 넘었어요. 코드를 다시 받아 주세요."));

        // 예외 응답이어도 시도 횟수는 커밋되어야 함
        assertThat(latest(email).getAttemptCount()).isEqualTo(5);

        // 5번 넘으면 맞는 코드도 거부
        verifyCode(email, code)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("입력 횟수를 넘었어요. 코드를 다시 받아 주세요."));
        assertThat(latest(email).getVerifiedDate()).isNull();
    }

    @Test
    void 메일_본문의_유효_시간도_같은_값() throws Exception {
        String email = newEmail();
        send(email, publicIp());
        org.mockito.ArgumentCaptor<String> text = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.ArgumentCaptor<String> html = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(email), anyString(), text.capture(), html.capture());
        assertThat(text.getValue()).contains("10분 안에 입력해 주세요");
        assertThat(html.getValue()).contains("10분 안에 입력해 주세요");
    }

    @Test
    void 만료_1초_전에는_인증된다() throws Exception {
        String email = newEmail();
        send(email, publicIp());
        String code = lastSentCode();

        at(now.plusMinutes(10).minusSeconds(1));
        verifyCode(email, code).andExpect(status().isOk());
    }

    @Test
    void 십분이_지나면_만료() throws Exception {
        String email = newEmail();
        send(email, publicIp());
        String code = lastSentCode();

        at(now.plusMinutes(10));
        verifyCode(email, code)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("인증 코드가 만료되었거나 없어요. 코드를 다시 받아 주세요."));
    }

    @Test
    void 새_코드를_받으면_예전_코드는_무효() throws Exception {
        String email = newEmail();
        send(email, publicIp());
        String oldCode = lastSentCode();

        at(now.plusMinutes(2));
        send(email, publicIp());
        String newCode = lastSentCode();

        if (!oldCode.equals(newCode)) {
            verifyCode(email, oldCode).andExpect(status().isBadRequest());
        }
        verifyCode(email, newCode).andExpect(status().isOk());
    }

    @Test
    void 이메일_형식이_틀리면_400() throws Exception {
        send("not-an-email", publicIp())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이메일 형식이 올바르지 않아요."));
    }

    @Test
    void 메일_발송이_실패하면_503이고_발송_횟수에_포함되지_않는다() throws Exception {
        String email = newEmail();
        willThrow(new MailSendException("smtp down")).given(emailSender).send(anyString(), anyString(), anyString(), anyString());

        send(email, publicIp())
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("메일을 보내지 못했어요. 잠시 후 다시 시도해 주세요."));

        assertThat(emailVerificationRepository.findFirstByEmailOrderByVerificationIdDesc(email)).isEmpty();
    }
}
