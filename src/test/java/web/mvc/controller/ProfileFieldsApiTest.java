package web.mvc.controller;

import com.fasterxml.jackson.databind.JsonNode;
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
import web.mvc.domain.TasteTag;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.repository.MemberTasteTagRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.repository.TasteTagRepository;
import web.mvc.support.TestMembers;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 4-2: 한 줄 메시지·원하는 데이트·취향 태그, 연락처 형태 검사, 공개 범위 (로컬 MySQL)
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProfileFieldsApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private MemberRepository memberRepository;
    @Autowired private TasteTagRepository tasteTagRepository;
    @Autowired private MemberTasteTagRepository memberTasteTagRepository;
    @Autowired private PlaceRepository placeRepository;
    @Autowired private BoardRepository boardRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final List<Long> createdTags = new ArrayList<>();
    private Board board;
    private Place place;

    @AfterEach
    void cleanUp() {
        if (board != null) boardRepository.deleteById(board.getBoardId());
        if (place != null) placeRepository.deleteById(place.getPlaceId());
        testMembers.cleanUp();
        createdTags.forEach(tasteTagRepository::deleteById);
    }

    private ResultActions update(String bearer, String key, Object value) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put(key, value);
        return mockMvc.perform(put("/members/my").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions saveTags(String bearer, List<Long> tagIds) throws Exception {
        return mockMvc.perform(put("/members/my/tags").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(Map.of("tagIds", tagIds))));
    }

    private List<Long> activeTagIds(int count) {
        return tasteTagRepository.findByActiveTrueOrderBySortOrderAsc().stream().limit(count).map(TasteTag::getTagId).toList();
    }

    private TasteTag hiddenTag() {
        TasteTag tag = new TasteTag();
        tag.setName("it숨김" + System.nanoTime() % 10000);
        tag.setSortOrder(999);
        tag.setActive(false);
        tag = tasteTagRepository.save(tag);
        createdTags.add(tag.getTagId());
        return tag;
    }

    // ---------- 한 줄 메시지·원하는 데이트 ----------

    @Test
    void 한_줄_메시지와_원하는_데이트는_보낸_것만_저장하고_빈_값이면_비운다() throws Exception {
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));

        update(bearer, "headline", "  주말엔 전시 보러 가요  ").andExpect(status().isOk())
                .andExpect(jsonPath("$.headline").value("주말엔 전시 보러 가요"));
        update(bearer, "wantedDate", "조용한 카페에서 이야기 많이 하는 데이트").andExpect(status().isOk())
                .andExpect(jsonPath("$.headline").value("주말엔 전시 보러 가요"))
                .andExpect(jsonPath("$.wantedDate").value("조용한 카페에서 이야기 많이 하는 데이트"));

        update(bearer, "headline", "").andExpect(status().isOk())
                .andExpect(jsonPath("$.headline").doesNotExist())
                .andExpect(jsonPath("$.wantedDate").value("조용한 카페에서 이야기 많이 하는 데이트"));
    }

    @Test
    void 글자_수_제한() throws Exception {
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));

        update(bearer, "headline", "가".repeat(41)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("한 줄 메시지는 40자 이하로 입력해 주세요."));
        update(bearer, "headline", "가".repeat(40)).andExpect(status().isOk());
        update(bearer, "wantedDate", "가".repeat(201)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("원하는 데이트는 200자 이하로 입력해 주세요."));
        update(bearer, "wantedDate", "가".repeat(200)).andExpect(status().isOk());
        update(bearer, "introduce", "가".repeat(500)).andExpect(status().isOk());
    }

    @Test
    void 연락처_형태는_네_항목_모두_거부하고_아무것도_바꾸지_않는다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);

        update(bearer, "headline", "카톡 lov3_me 연락 주세요").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("연락처로 보이는 부분이 있어요: '카톡 lov3_me'"));
        update(bearer, "introduce", "편하게 010-1234-5678로 문자 주세요").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("연락처로 보이는 부분이 있어요: '010-1234-5678'"));
        update(bearer, "wantedDate", "open.kakao.com/o/abc 로 와요").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("연락처로 보이는 부분이 있어요: 'open.kakao.com/o/abc'"));
        update(bearer, "name", "@lov3me").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("연락처로 보이는 부분이 있어요: '@lov3me'"));

        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getHeadline()).isNull();
        assertThat(saved.getIntroduce()).isEqualTo(me.getIntroduce());
        assertThat(saved.getName()).isEqualTo(me.getName());

        // 키워드만 있는 문장은 통과
        update(bearer, "headline", "인스타 감성 카페 좋아해요").andExpect(status().isOk());
        update(bearer, "introduce", "카톡은 잘 안 봐요").andExpect(status().isOk());
    }

    // ---------- 취향 태그 ----------

    @Test
    void 태그_목록은_누구나_보고_숨긴_태그는_빠진다() throws Exception {
        TasteTag hidden = hiddenTag();
        String body = mockMvc.perform(get("/tags")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode tags = objectMapper.readTree(body);

        List<String> names = new ArrayList<>();
        tags.forEach(t -> names.add(t.get("name").asText()));
        assertThat(names).contains("카페", "보드게임", "술 안 마심").doesNotContain(hidden.getName());
        assertThat(names.indexOf("카페")).isLessThan(names.indexOf("액티비티"));
    }

    @Test
    void 태그는_최대_5개_보낸_목록으로_교체() throws Exception {
        String bearer = testMembers.bearer(testMembers.create("ROLE_USER"));
        List<Long> six = activeTagIds(6);

        saveTags(bearer, six.subList(0, 3)).andExpect(status().isOk()).andExpect(jsonPath("$.tags.length()").value(3));
        saveTags(bearer, six.subList(2, 5)).andExpect(status().isOk())
                .andExpect(jsonPath("$.tags.length()").value(3))
                .andExpect(jsonPath("$.tags[0].tagId").value(six.get(2)));
        saveTags(bearer, List.of()).andExpect(status().isOk()).andExpect(jsonPath("$.tags.length()").value(0));

        saveTags(bearer, six).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("취향 태그는 최대 5개까지 고를 수 있어요."));
        saveTags(bearer, List.of(six.get(0), six.get(0))).andExpect(status().isBadRequest());
        saveTags(bearer, List.of(99999999L)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("고를 수 없는 태그가 있어요."));
        saveTags(bearer, List.of(hiddenTag().getTagId())).andExpect(status().isBadRequest());
    }

    @Test
    void 숨겨진_태그는_응답에서_빠지고_다시_저장해도_DB에는_남는다() throws Exception {
        Member me = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(me);
        TasteTag tag = new TasteTag();
        tag.setName("it태그" + System.nanoTime() % 10000);
        tag.setSortOrder(998);
        tag = tasteTagRepository.save(tag);
        createdTags.add(tag.getTagId());
        saveTags(bearer, List.of(tag.getTagId(), activeTagIds(1).get(0))).andExpect(status().isOk());

        tag.setActive(false);
        tasteTagRepository.save(tag);

        mockMvc.perform(get("/members/my").header("Authorization", bearer)).andExpect(jsonPath("$.tags.length()").value(1));
        saveTags(bearer, List.of(activeTagIds(2).get(1))).andExpect(status().isOk()).andExpect(jsonPath("$.tags.length()").value(1));
        // 숨긴 태그 연결은 그대로 (다시 보이게 하면 돌아옴)
        assertThat(memberTasteTagRepository.findAll()).filteredOn(mt -> mt.getMember().getMemberNo().equals(me.getMemberNo())).hasSize(2);
    }

    // ---------- 공개 범위 ----------

    @Test
    void 한_줄_메시지는_공개_태그와_자기소개는_로그인_원하는_데이트는_본인만() throws Exception {
        Member writer = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(writer);
        update(bearer, "headline", "전시 좋아해요");
        update(bearer, "introduce", "안녕하세요");
        update(bearer, "wantedDate", "비밀 데이트 취향");
        saveTags(bearer, activeTagIds(2));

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
                .andExpect(jsonPath("$.member.headline").value("전시 좋아해요"))
                .andExpect(jsonPath("$.member.tags").doesNotExist())
                .andExpect(jsonPath("$.member.introduce").doesNotExist())
                .andExpect(jsonPath("$.member.wantedDate").doesNotExist());
        mockMvc.perform(get("/boards/" + board.getBoardId()).header("Authorization", testMembers.bearer("ROLE_USER")))
                .andExpect(jsonPath("$.member.headline").value("전시 좋아해요"))
                .andExpect(jsonPath("$.member.tags.length()").value(2))
                .andExpect(jsonPath("$.member.introduce").value("안녕하세요"))
                .andExpect(jsonPath("$.member.wantedDate").doesNotExist());
        mockMvc.perform(get("/members/my").header("Authorization", bearer))
                .andExpect(jsonPath("$.wantedDate").value("비밀 데이트 취향"));
    }

    @Test
    void 탈퇴하면_한_줄_메시지_원하는_데이트_태그를_지운다() throws Exception {
        Member me = testMembers.create("ROLE_USER", LocalDate.of(2000, 1, 1), passwordEncoder.encode("abcd1234"));
        String bearer = testMembers.bearer(me);
        update(bearer, "headline", "안녕");
        update(bearer, "wantedDate", "산책");
        saveTags(bearer, activeTagIds(2));

        mockMvc.perform(post("/members/my/withdraw").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pwd\":\"abcd1234\"}"))
                .andExpect(status().isNoContent());

        Member saved = memberRepository.findById(me.getMemberNo()).orElseThrow();
        assertThat(saved.getHeadline()).isNull();
        assertThat(saved.getWantedDate()).isNull();
        assertThat(memberTasteTagRepository.findAll()).noneMatch(mt -> mt.getMember().getMemberNo().equals(me.getMemberNo()));
    }
}
