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
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 4-1 온보딩: 로그인 응답의 남은 필수 단계(NAME → GENDER, 2026-12-09), 닉네임·성별 입력. 지역 단계는 UNIV3 U1, 생년월일 단계는 2026-12-09에 삭제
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

    // 가입 직후 회원: 닉네임·성별 없음
    private Member newMember() {
        Member member = member("ROLE_USER", null, null);
        member.setName(null);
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

        login(newMember())                                // 새로 가입한 회원
                .andExpect(jsonPath("$.onboardingSteps", contains("NAME", "GENDER")));
        login(member("ROLE_USER", birth, null))           // 성별 없는 기존 회원
                .andExpect(jsonPath("$.onboardingSteps", contains("GENDER")));
        login(member("ROLE_USER", null, "MALE"))          // 생년월일 없어도 단계 없음 (과팅 첫 참여 때 받음)
                .andExpect(jsonPath("$.onboardingSteps", empty()));
        login(member("ROLE_USER", birth, "OTHER"))        // 기존 OTHER 회원도 성별 있음으로 봄
                .andExpect(jsonPath("$.onboardingSteps", empty()));
        login(member("ROLE_ADMIN", null, null))           // 관리자는 없음
                .andExpect(jsonPath("$.onboardingSteps", empty()));
    }

    @Test
    void 단계를_마칠_때마다_목록이_줄고_다_끝나면_빈_목록() throws Exception {
        String bearer = testMembers.bearer(newMember());
        String name = "온" + UUID.randomUUID().toString().substring(0, 6);

        json(put("/members/my/name"), bearer, Map.of("name", "  " + name + " "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.onboardingSteps", contains("GENDER")));
        json(put("/members/my/gender"), bearer, Map.of("gender", "FEMALE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gender").value("FEMALE"))
                .andExpect(jsonPath("$.onboardingSteps", empty()));

        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(jsonPath("$.onboardingSteps", empty()));
        json(put("/members/my/name"), bearer, Map.of("name", "다른이름"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("닉네임은 이미 정했어요. 마이페이지에서 바꿀 수 있어요."));
    }

    @Test
    void 닉네임은_길이_중복_연락처_검사() throws Exception {
        String bearer = testMembers.bearer(newMember());
        Member other = member("ROLE_USER", null, "MALE");

        json(put("/members/my/name"), bearer, Map.of("name", "가")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("닉네임은 2~10자로 입력해 주세요."));
        json(put("/members/my/name"), bearer, Map.of("name", "가나다라마바사아자차카")).andExpect(status().isBadRequest());
        json(put("/members/my/name"), bearer, Map.of("name", " " + other.getName() + " ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이미 사용 중인 닉네임이에요."));
        json(put("/members/my/name"), bearer, Map.of("name", "010-1234-5678")).andExpect(status().isBadRequest());   // 엄격 모드
        json(put("/members/my/name"), bearer, Map.of("name", "Withdrawn_")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("사용할 수 없는 닉네임이에요."));
    }

    @Test
    void 닉네임이_없으면_조회만_되고_쓰기는_403_닉네임_성별_입력은_가능() throws Exception {
        String bearer = testMembers.bearer(newMember());

        mockMvc.perform(get("/boards").header("Authorization", bearer)).andExpect(status().isOk());
        json(post("/boards"), bearer, Map.of("title", "t", "content", "c"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("닉네임을 먼저 정해 주세요."));
        json(put("/members/my"), bearer, Map.of("introduce", "안녕")).andExpect(status().isForbidden());
        json(put("/members/my/gender"), bearer, Map.of("gender", "MALE")).andExpect(status().isOk());   // 순서는 화면이 맞춤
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
    void 성별_지역이_없어도_서버는_다른_요청을_막지_않는다() throws Exception {
        Member member = member("ROLE_USER", LocalDate.of(2000, 1, 1), null);

        json(put("/members/my"), testMembers.bearer(member), Map.of("name", member.getName()))
                .andExpect(status().isOk());
    }
}
