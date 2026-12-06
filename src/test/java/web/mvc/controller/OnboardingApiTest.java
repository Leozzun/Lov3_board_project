package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Member;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.RegionRepository;
import web.mvc.support.TestMembers;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 4-1 온보딩: 로그인 응답의 남은 필수 단계(BIRTH_DATE → GENDER → REGION), 성별·지역 입력
 */
@SpringBootTest
@AutoConfigureMockMvc
class OnboardingApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private MemberRepository memberRepository;
    @Autowired private RegionRepository regionRepository;

    @AfterEach
    void cleanUp() {
        testMembers.cleanUp();
    }

    // 성별·생년월일을 원하는 대로 둔 회원 (지역 없음)
    private Member member(String role, LocalDate birthDate, String gender) {
        Member member = testMembers.create(role, birthDate, passwordEncoder.encode("abcd1234"));
        member.setGender(gender);
        return memberRepository.save(member);
    }

    private ResultActions login(Member member) throws Exception {
        return mockMvc.perform(post("/login").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("username", member.getId()).param("password", "abcd1234"));
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                               String bearer, Object body) throws Exception {
        return mockMvc.perform(builder.header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private Long firstRegionId() {
        return regionRepository.findAllByOrderBySortOrderAsc().get(0).getRegionId();
    }

    @Test
    void 로그인_응답에_빠진_필수_단계만_순서대로() throws Exception {
        LocalDate birth = LocalDate.of(2000, 1, 1);

        login(member("ROLE_USER", birth, null))          // 새로 가입한 회원
                .andExpect(jsonPath("$.onboardingSteps", contains("GENDER", "REGION")));
        login(member("ROLE_USER", null, null))           // 생년월일·성별 없는 기존 회원
                .andExpect(jsonPath("$.onboardingSteps", contains("BIRTH_DATE", "GENDER", "REGION")));
        login(member("ROLE_USER", birth, "MALE"))        // 성별 있는 기존 회원 → 지역만
                .andExpect(jsonPath("$.onboardingSteps", contains("REGION")));
        login(member("ROLE_USER", birth, "OTHER"))       // 기존 OTHER 회원도 성별 있음으로 봄
                .andExpect(jsonPath("$.onboardingSteps", contains("REGION")));
        login(member("ROLE_ADMIN", null, null))          // 관리자는 없음
                .andExpect(jsonPath("$.onboardingSteps", empty()));
    }

    @Test
    void 단계를_마칠_때마다_목록이_줄고_다_끝나면_빈_목록() throws Exception {
        Member member = member("ROLE_USER", null, null);
        String bearer = testMembers.bearer(member);

        json(put("/members/my/birth-date"), bearer, Map.of("birthDate", "1996-06-06"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.onboardingSteps", contains("GENDER", "REGION")));
        json(put("/members/my/gender"), bearer, Map.of("gender", "FEMALE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gender").value("FEMALE"))
                .andExpect(jsonPath("$.onboardingSteps", contains("REGION")));
        json(put("/members/my/regions"), bearer, Map.of("regionIds", List.of(firstRegionId())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.onboardingSteps", empty()));

        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(jsonPath("$.onboardingSteps", empty()));
    }

    @Test
    void 성별은_남녀만_한_번만() throws Exception {
        String bearer = testMembers.bearer(member("ROLE_USER", LocalDate.of(2000, 1, 1), null));

        json(put("/members/my/gender"), bearer, Map.of("gender", "OTHER"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("성별을 선택해 주세요."));
        json(put("/members/my/gender"), bearer, Map.of("gender", "x"))
                .andExpect(status().isBadRequest());

        json(put("/members/my/gender"), bearer, Map.of("gender", "MALE")).andExpect(status().isOk());

        json(put("/members/my/gender"), bearer, Map.of("gender", "FEMALE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("성별은 이미 입력했어요. 바꾸려면 관리자에게 문의해 주세요."));
    }

    @Test
    void 성별이_이미_있으면_400() throws Exception {
        String bearer = testMembers.bearer(member("ROLE_USER", LocalDate.of(2000, 1, 1), "OTHER"));

        json(put("/members/my/gender"), bearer, Map.of("gender", "MALE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("성별은 이미 입력했어요. 바꾸려면 관리자에게 문의해 주세요."));
    }

    @Test
    void 생년월일이_없으면_성별_지역도_먼저_막힌다() throws Exception {
        String bearer = testMembers.bearer(member("ROLE_USER", null, null));

        json(put("/members/my/gender"), bearer, Map.of("gender", "MALE"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("생년월일을 먼저 입력해 주세요."));
        json(put("/members/my/regions"), bearer, Map.of("regionIds", List.of(firstRegionId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void 성별_지역이_없어도_서버는_다른_요청을_막지_않는다() throws Exception {
        Member member = member("ROLE_USER", LocalDate.of(2000, 1, 1), null);

        json(put("/members/my"), testMembers.bearer(member), Map.of("name", member.getName()))
                .andExpect(status().isOk());
    }
}
