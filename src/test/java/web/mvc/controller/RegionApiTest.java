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
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.domain.Place;
import web.mvc.domain.Region;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.EmailVerificationRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.repository.RegionRepository;
import web.mvc.service.EmailSender;
import web.mvc.support.TestMembers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 4-1: 활동 지역 (목록, 가입 필수, 수정, 공개 응답)
@SpringBootTest
@AutoConfigureMockMvc
class RegionApiTest {

    private static final Pattern CODE = Pattern.compile("(\\d{6})");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private RegionRepository regionRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private EmailVerificationRepository emailVerificationRepository;
    @Autowired private BoardRepository boardRepository;
    @Autowired private PlaceRepository placeRepository;

    @MockBean private EmailSender emailSender;

    private List<Region> regions;
    private Board board;
    private Place place;

    @BeforeEach
    void setUp() {
        regions = regionRepository.findAllByOrderBySortOrderAsc();
    }

    @AfterEach
    void cleanUp() {
        if (board != null) boardRepository.deleteById(board.getBoardId());
        if (place != null) placeRepository.deleteById(place.getPlaceId());
        emailVerificationRepository.deleteAll(emailVerificationRepository.findAll().stream()
                .filter(v -> v.getEmail().endsWith(TestMembers.EMAIL_DOMAIN)).toList());
        testMembers.cleanUp();
    }

    private Long id(int index) {
        return regions.get(index).getRegionId();
    }

    private String random(int length) {
        return UUID.randomUUID().toString().replace("-", "").substring(0, length);
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                               String bearer, Object body) throws Exception {
        if (bearer != null) builder.header("Authorization", bearer);
        return mockMvc.perform(builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions signUp(List<Long> regionIds) throws Exception {
        String email = "it-" + random(8) + TestMembers.EMAIL_DOMAIN;
        json(post("/members/email-verifications"), null, Map.of("email", email)).andExpect(status().isOk());
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).send(anyString(), anyString(), text.capture(), anyString());
        Matcher m = CODE.matcher(text.getValue());
        assertThat(m.find()).isTrue();
        String token = objectMapper.readTree(json(post("/members/email-verifications/verify"), null,
                Map.of("email", email, "code", m.group(1))).andReturn().getResponse().getContentAsString()).get("signupToken").asText();

        Map<String, Object> body = new HashMap<>();
        String id = "it" + random(8);
        body.put("id", id);
        body.put("pwd", "abcd1234");
        body.put("name", "t" + random(6));
        body.put("email", email);
        body.put("signupToken", token);
        body.put("gender", "FEMALE");
        body.put("birthDate", "1998-04-04");
        body.put("agreeTermsOfService", true);
        body.put("agreePrivacyCollection", true);
        body.put("agreeOverseasTransfer", true);
        if (regionIds != null) body.put("regionIds", regionIds);
        ResultActions result = json(post("/members"), null, body);
        memberRepository.findById(id).ifPresent(member -> testMembers.track(member.getMemberNo()));
        return result;
    }

    @Test
    void 지역_목록은_수도권_67개이고_인천은_개편_후_구() throws Exception {
        mockMvc.perform(get("/regions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(67))
                .andExpect(jsonPath("$[0].name").value("서울 종로구"))
                .andExpect(jsonPath("$[*].name", hasItem("인천 검단구")))
                .andExpect(jsonPath("$[*].name", hasItem("인천 제물포구")))
                .andExpect(jsonPath("$[*].name", hasItem("경기 수원시")));
    }

    @Test
    void 가입할_때_지역은_1에서_3개() throws Exception {
        signUp(null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("활동 지역을 1~3개 선택해 주세요."));
        signUp(List.of()).andExpect(status().isBadRequest());
        signUp(List.of(id(0), id(1), id(2), id(3))).andExpect(status().isBadRequest());
        signUp(List.of(999999L)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("선택할 수 없는 지역이 있어요."));
    }

    @Test
    void 가입하면_지역이_저장되고_중복은_하나로_친다() throws Exception {
        signUp(List.of(id(3), id(3), id(30)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.regions.length()").value(2))
                .andExpect(jsonPath("$.regions[0].name").value(regions.get(3).getDisplayName()));
    }

    @Test
    void 내_정보_수정으로_지역을_바꾸고_같은_지역을_다시_골라도_된다() throws Exception {
        Member member = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(member);

        json(put("/members/my"), bearer, Map.of("name", member.getName(), "regionIds", List.of(id(0), id(1))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.regions.length()").value(2));
        // id(1)은 그대로 다시 선택 (삭제 → 추가 순서가 맞아야 unique 제약에 안 걸림)
        json(put("/members/my"), bearer, Map.of("name", member.getName(), "regionIds", List.of(id(1), id(2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regions[*].regionId", hasItem(id(1).intValue())))
                .andExpect(jsonPath("$.regions[*].regionId", hasItem(id(2).intValue())))
                .andExpect(jsonPath("$.regions.length()").value(2));
        // regionIds를 안 보내면 그대로
        json(put("/members/my"), bearer, Map.of("name", member.getName()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.regions.length()").value(2));
        // 빈 목록은 거부
        json(put("/members/my"), bearer, Map.of("name", member.getName(), "regionIds", List.of()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 게시글의_작성자_공개_정보에_지역_이름이_나온다() throws Exception {
        Member writer = testMembers.create("ROLE_USER");
        json(put("/members/my"), testMembers.bearer(writer), Map.of("name", writer.getName(), "regionIds", List.of(id(40))))
                .andExpect(status().isOk());

        place = new Place();
        place.setPlaceName("테스트장소");
        place = placeRepository.save(place);
        board = new Board();
        board.setTitle("t");
        board.setContent("c");
        board.setMember(writer);
        board.setPlace(place);
        board = boardRepository.save(board);

        mockMvc.perform(get("/boards/" + board.getBoardId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.member.regions[0]").value(regions.get(40).getDisplayName()));
    }
}
