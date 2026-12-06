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
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.domain.Place;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.support.TestMembers;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 3-3: 회원 상태(정지)와 생년월일 입력 (로컬 MySQL)
 * - JWTFilter가 요청마다 DB에서 상태를 확인 → 정지·삭제 직후 기존 토큰도 401
 * - 생년월일 없는 회원은 GET만 허용, 쓰기 요청 403 (생년월일 입력은 예외)
 * - 이용 정지 회원의 게시글은 목록·검색·장소별·상세에서 숨김 (관리자는 보임)
 */
@SpringBootTest
@AutoConfigureMockMvc
class MemberStatusApiTest {

    private static final String SUSPENDED_MESSAGE = "이용이 정지된 계정이에요. 관리자에게 문의해 주세요.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TestMembers testMembers;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Board board;
    private Place place;

    @AfterEach
    void cleanUp() {
        if (board != null) boardRepository.deleteById(board.getBoardId());
        if (place != null) placeRepository.deleteById(place.getPlaceId());
        testMembers.cleanUp();
    }

    private void setStatus(Member member, String status) {
        Member m = memberRepository.findById(member.getMemberNo()).orElseThrow();
        m.setStatus(status);
        memberRepository.save(m);
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                               String bearer, Object body) throws Exception {
        return mockMvc.perform(builder.header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    // ---------- 요청마다 상태 확인 ----------

    @Test
    void 정지되면_이미_받은_토큰도_바로_401() throws Exception {
        Member member = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(member);
        mockMvc.perform(get("/members/my").header("Authorization", bearer)).andExpect(status().isOk());

        setStatus(member, Member.STATUS_SUSPENDED);

        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value(SUSPENDED_MESSAGE));
        // 공개 API에 토큰을 붙여 보내도 401 (프론트가 토큰을 지우고 로그인 화면으로)
        mockMvc.perform(get("/boards").header("Authorization", bearer)).andExpect(status().isUnauthorized());
    }

    @Test
    void 회원이_DB에_없으면_토큰이_유효해도_401() throws Exception {
        Member member = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(member);
        memberRepository.deleteById(member.getMemberNo());

        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("로그인 정보를 찾을 수 없어요. 다시 로그인해 주세요."));
    }

    // ---------- 생년월일 미입력 회원 ----------

    @Test
    void 생년월일_없는_회원은_조회만_되고_쓰기는_403_생년월일_입력은_가능() throws Exception {
        Member member = testMembers.create("ROLE_USER", null, "x");
        String bearer = testMembers.bearer(member);

        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onboardingSteps[0]").value("BIRTH_DATE"));
        mockMvc.perform(get("/boards").header("Authorization", bearer)).andExpect(status().isOk());

        json(put("/members/my"), bearer, Map.of("name", member.getName()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("생년월일을 먼저 입력해 주세요."));
        json(post("/boards"), bearer, Map.of("title", "t", "content", "c", "placeId", 1))
                .andExpect(status().isForbidden());

        json(put("/members/my/birth-date"), bearer, Map.of("birthDate", "1995-05-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.birthDate").value("1995-05-05"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.onboardingSteps", not(hasItem("BIRTH_DATE"))));

        // 같은 토큰으로 바로 쓰기 가능 (요청마다 DB 확인)
        json(put("/members/my"), bearer, Map.of("name", member.getName())).andExpect(status().isOk());
    }

    @Test
    void 생년월일은_한_번만_입력() throws Exception {
        Member member = testMembers.create("ROLE_USER", null, "x");
        String bearer = testMembers.bearer(member);
        json(put("/members/my/birth-date"), bearer, Map.of("birthDate", "1995-05-05")).andExpect(status().isOk());

        json(put("/members/my/birth-date"), bearer, Map.of("birthDate", "1990-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("생년월일은 이미 입력했어요. 바꾸려면 관리자에게 문의해 주세요."));
    }

    @Test
    void 미래_날짜는_거부() throws Exception {
        Member member = testMembers.create("ROLE_USER", null, "x");

        json(put("/members/my/birth-date"), testMembers.bearer(member), Map.of("birthDate", LocalDate.now().plusDays(1).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("생년월일이 올바르지 않아요."));
    }

    @Test
    void 만_19세_미만이면_정지되고_이후_요청은_401() throws Exception {
        Member member = testMembers.create("ROLE_USER", null, "x");
        String bearer = testMembers.bearer(member);

        json(put("/members/my/birth-date"), bearer, Map.of("birthDate", LocalDate.now().minusYears(18).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.statusReason").value("UNDER_AGE"));

        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(SUSPENDED_MESSAGE));
    }

    @Test
    void 관리자_계정은_생년월일이_없어도_쓰기_가능() throws Exception {
        Member admin = testMembers.create("ROLE_ADMIN", null, "x");

        json(put("/members/my"), testMembers.bearer(admin), Map.of("name", admin.getName()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onboardingSteps.length()").value(0));
    }

    // ---------- 로그인 ----------

    private ResultActions login(String id, String password) throws Exception {
        return mockMvc.perform(post("/login").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("username", id).param("password", password));
    }

    @Test
    void 로그인_응답의_온보딩_단계에_생년월일_입력_필요_여부() throws Exception {
        Member noBirth = testMembers.create("ROLE_USER", null, passwordEncoder.encode("abcd1234"));
        Member withBirth = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));

        login(noBirth.getId(), "abcd1234").andExpect(status().isOk()).andExpect(jsonPath("$.onboardingSteps[0]").value("BIRTH_DATE"));
        login(withBirth.getId(), "abcd1234").andExpect(status().isOk()).andExpect(jsonPath("$.onboardingSteps", not(hasItem("BIRTH_DATE"))));
    }

    @Test
    void 정지_회원은_비밀번호가_맞을_때만_정지_안내_틀리면_일반_실패() throws Exception {
        Member member = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        setStatus(member, Member.STATUS_SUSPENDED);

        login(member.getId(), "abcd1234")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(SUSPENDED_MESSAGE));

        // 비밀번호가 틀리면 정지 여부를 알려주지 않음
        login(member.getId(), "wrong1234")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 올바르지 않습니다."));
    }

    // ---------- 관리자 수정 ----------

    @Test
    void 관리자는_정지와_해제를_할_수_있고_정지_즉시_그_회원의_토큰은_401() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        Member target = testMembers.create("ROLE_USER");
        String targetBearer = testMembers.bearer(target);

        json(patch("/admin/members/" + target.getMemberNo()), admin, Map.of("status", "SUSPENDED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.statusReason").value("ADMIN"));
        mockMvc.perform(get("/members/my").header("Authorization", targetBearer)).andExpect(status().isUnauthorized());

        json(patch("/admin/members/" + target.getMemberNo()), admin, Map.of("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.statusReason").doesNotExist());
        mockMvc.perform(get("/members/my").header("Authorization", targetBearer)).andExpect(status().isOk());
    }

    @Test
    void 관리자가_만_19세_미만으로_고치면_자동_정지되고_해제는_불가() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");
        Member target = testMembers.create("ROLE_USER");

        json(patch("/admin/members/" + target.getMemberNo()), admin,
                Map.of("birthDate", LocalDate.now().minusYears(18).toString(), "gender", "FEMALE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gender").value("FEMALE"))
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.statusReason").value("UNDER_AGE"));

        json(patch("/admin/members/" + target.getMemberNo()), admin, Map.of("status", "ACTIVE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("만 19세 미만 회원은 정지를 해제할 수 없어요."));
    }

    @Test
    void 관리자_수정_입력값_검사() throws Exception {
        Member adminMember = testMembers.create("ROLE_ADMIN");
        String admin = testMembers.bearer(adminMember);
        Member target = testMembers.create("ROLE_USER");

        json(patch("/admin/members/" + target.getMemberNo()), admin, Map.of("status", "WITHDRAWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("상태는 ACTIVE 또는 SUSPENDED로만 바꿀 수 있어요."));
        json(patch("/admin/members/" + target.getMemberNo()), admin, Map.of("gender", "X"))
                .andExpect(status().isBadRequest());
        json(patch("/admin/members/" + adminMember.getMemberNo()), admin, Map.of("status", "SUSPENDED"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("본인 계정은 정지할 수 없어요."));
        // 일반 회원은 관리자 API 불가
        json(patch("/admin/members/" + target.getMemberNo()), testMembers.bearer("ROLE_USER"), Map.of("status", "SUSPENDED"))
                .andExpect(status().isForbidden());
    }

    // ---------- 정지 회원의 게시글 숨김 ----------

    @Test
    void 정지_회원의_게시글은_목록_검색_장소별_상세에서_숨기고_관리자에게는_보인다() throws Exception {
        Member writer = testMembers.create("ROLE_USER");
        String title = "hidden-" + UUID.randomUUID().toString().substring(0, 8);

        place = new Place();
        place.setPlaceName("테스트장소");
        place = placeRepository.save(place);
        board = new Board();
        board.setTitle(title);
        board.setContent("내용");
        board.setMember(writer);
        board.setPlace(place);
        board = boardRepository.save(board);
        Long id = board.getBoardId();

        // 정지 전: 보임
        mockMvc.perform(get("/boards")).andExpect(jsonPath("$.content[*].boardId", hasItem(id.intValue())));

        setStatus(writer, Member.STATUS_SUSPENDED);

        // 정지 후: 비로그인·일반 회원에게 숨김
        String user = testMembers.bearer("ROLE_USER");
        mockMvc.perform(get("/boards")).andExpect(jsonPath("$.content[*].boardId", not(hasItem(id.intValue()))));
        mockMvc.perform(get("/boards").header("Authorization", user))
                .andExpect(jsonPath("$.content[*].boardId", not(hasItem(id.intValue()))));
        mockMvc.perform(get("/boards/search").param("keyword", title)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/boards/place/" + place.getPlaceId())).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/boards/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        // 숨긴 글에 데이트 신청도 불가
        json(post("/boards/" + id + "/date-requests"), user, Map.of("message", "안녕하세요"))
                .andExpect(status().isNotFound());

        // 관리자는 보임
        String admin = testMembers.bearer("ROLE_ADMIN");
        mockMvc.perform(get("/boards").header("Authorization", admin))
                .andExpect(jsonPath("$.content[*].boardId", hasItem(id.intValue())));
        mockMvc.perform(get("/boards/search").param("keyword", title).header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/boards/place/" + place.getPlaceId()).header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/boards/" + id).header("Authorization", admin)).andExpect(status().isOk());

        assertThat(boardRepository.findById(id)).isPresent();   // 지운 게 아니라 숨긴 것
    }
}
