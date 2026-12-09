package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Member;
import web.mvc.jwt.JWTUtil;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.SchoolRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 내 정보 수정: 성별·생년월일·이메일은 바뀌지 않음, 닉네임 규칙, 비밀번호 변경 (로컬 MySQL)
@SpringBootTest
@AutoConfigureMockMvc
class MemberUpdateApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JWTUtil jwtUtil;

    @Autowired
    private SchoolRepository schoolRepository;

    private Member me;
    private Member other;

    private String random(int length) {
        return UUID.randomUUID().toString().replace("-", "").substring(0, length);
    }

    private Member saveMember() {
        Member member = new Member();
        member.setId("it" + random(8));
        member.setPwd(passwordEncoder.encode("abcd1234"));
        member.setName("t" + random(6));
        member.setEmail("it-" + random(8) + "@lov3-test.example");
        member.setGender("MALE");
        member.setBirthDate(LocalDate.of(2000, 1, 1));
        member.setRole("ROLE_USER");
        member.setSchool(schoolRepository.findBySchoolName("신구대학교").orElseThrow());     // 학교 인증 전 회원은 403 (2026-12-09)
        member.setSchoolVerifiedDate(LocalDateTime.now());
        member.setSchoolEmailHash(random(32) + random(32));
        return memberRepository.save(member);
    }

    @BeforeEach
    void setUp() {
        me = saveMember();
        other = saveMember();
    }

    @AfterEach
    void cleanUp() {
        memberRepository.delete(me);
        memberRepository.delete(other);
    }

    private ResultActions update(Map<String, Object> body) throws Exception {
        return mockMvc.perform(put("/members/my")
                .header("Authorization", "Bearer " + jwtUtil.createJwt(me, "ROLE_USER", 60_000L))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private Map<String, Object> body(String name) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("introduce", "소개");
        return body;
    }

    @Test
    void 성별_생년월일_이메일_나이는_보내도_바뀌지_않는다() throws Exception {
        Map<String, Object> body = body("새닉네임" + random(2));
        body.put("gender", "FEMALE");
        body.put("birthDate", "2010-05-05");
        body.put("email", "changed@example.com");
        body.put("age", 99);

        update(body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gender").value("MALE"))
                .andExpect(jsonPath("$.birthDate").value("2000-01-01"));

        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getName()).isEqualTo(body.get("name"));
        assertThat(saved.getGender()).isEqualTo("MALE");
        assertThat(saved.getBirthDate()).isEqualTo(LocalDate.of(2000, 1, 1));
        assertThat(saved.getEmail()).isEqualTo(me.getEmail());
    }

    @Test
    void 다른_회원의_닉네임은_거부하고_내_닉네임은_그대로_저장_가능() throws Exception {
        update(body(other.getName()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이미 사용 중인 닉네임이에요."));

        update(body(me.getName())).andExpect(status().isOk());
    }

    @Test
    void 비밀번호는_현재_비밀번호가_맞고_규칙을_지켜야_바뀐다() throws Exception {
        Map<String, Object> wrongCurrent = body(me.getName());
        wrongCurrent.put("currentPwd", "wrong1234");
        wrongCurrent.put("pwd", "newpass123");
        update(wrongCurrent)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("현재 비밀번호가 올바르지 않아요."));

        Map<String, Object> weak = body(me.getName());
        weak.put("currentPwd", "abcd1234");
        weak.put("pwd", "short1");
        update(weak)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("비밀번호는 8~64자로, 영문과 숫자를 모두 포함해 주세요. (공백·한글 제외)"));

        Map<String, Object> ok = body(me.getName());
        ok.put("currentPwd", "abcd1234");
        ok.put("pwd", "newpass123");
        update(ok).andExpect(status().isOk());

        assertThat(passwordEncoder.matches("newpass123",
                memberRepository.findById(me.getMemberNo()).orElseThrow().getPwd())).isTrue();
    }

    @Test
    void 비밀번호를_안_보내면_그대로() throws Exception {
        update(body(me.getName())).andExpect(status().isOk());

        assertThat(passwordEncoder.matches("abcd1234",
                memberRepository.findById(me.getMemberNo()).orElseThrow().getPwd())).isTrue();
    }

    // ---------- 보낸 항목만 수정 ----------

    private Map<String, Object> only(String key, Object value) {
        Map<String, Object> body = new HashMap<>();
        body.put(key, value);
        return body;
    }

    @Test
    void 닉네임만_보내면_자기소개는_그대로() throws Exception {
        update(Map.of("name", me.getName(), "introduce", "원래 소개")).andExpect(status().isOk());

        String newName = "새" + random(5);
        update(only("name", newName))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(newName))
                .andExpect(jsonPath("$.introduce").value("원래 소개"));
    }

    @Test
    void 자기소개만_보내면_닉네임은_그대로_검사도_안_한다() throws Exception {
        update(only("introduce", "  새 소개  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(me.getName()))
                .andExpect(jsonPath("$.introduce").value("새 소개"));   // 앞뒤 공백 제거
    }

    @Test
    void 빈_문자열을_보내면_자기소개를_비운다() throws Exception {
        update(only("introduce", "소개")).andExpect(status().isOk());

        update(only("introduce", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.introduce").doesNotExist());
        assertThat(memberRepository.findById(me.getMemberNo()).orElseThrow().getIntroduce()).isNull();
    }

    @Test
    void 아무것도_안_보내면_아무것도_안_바뀐다() throws Exception {
        update(Map.of("name", me.getName(), "introduce", "소개")).andExpect(status().isOk());

        update(Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(me.getName()))
                .andExpect(jsonPath("$.introduce").value("소개"));
    }

    @Test
    void 자기소개는_500자까지() throws Exception {
        update(only("introduce", "가".repeat(501)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("자기소개는 500자 이하로 입력해 주세요."));
        update(only("introduce", "가".repeat(500))).andExpect(status().isOk());
    }
}
