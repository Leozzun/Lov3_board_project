package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.domain.Place;
import web.mvc.domain.Region;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.PlaceRepository;
import web.mvc.repository.RegionRepository;
import web.mvc.support.TestMembers;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 4-1: 활동 지역 (목록, 온보딩 지역 입력, 내 정보 수정, 공개 응답)
@SpringBootTest
@AutoConfigureMockMvc
class RegionApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TestMembers testMembers;
    @Autowired private RegionRepository regionRepository;
    @Autowired private BoardRepository boardRepository;
    @Autowired private PlaceRepository placeRepository;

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
        testMembers.cleanUp();
    }

    private Long id(int index) {
        return regions.get(index).getRegionId();
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                               String bearer, Object body) throws Exception {
        return mockMvc.perform(builder.header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions setRegions(String bearer, Object regionIds) throws Exception {
        return json(put("/members/my/regions"), bearer, Map.of("regionIds", regionIds));
    }

    @Test
    void 지역_목록은_수도권_67개_비수도권_시도_14개이고_인천은_개편_후_구() throws Exception {
        mockMvc.perform(get("/regions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(81))
                .andExpect(jsonPath("$[67].name").value("부산"))           // 수도권 다음부터 (기존 id·순서 유지)
                .andExpect(jsonPath("$[67].sigungu").value("전체"))
                .andExpect(jsonPath("$[80].name").value("제주"))
                .andExpect(jsonPath("$[*].name", hasItem("경남")))
                .andExpect(jsonPath("$[*].sido", hasItem("강원특별자치도")))
                .andExpect(jsonPath("$[*].sido", hasItem("전북특별자치도")))
                .andExpect(jsonPath("$[0].name").value("서울 종로구"))
                .andExpect(jsonPath("$[*].name", hasItem("인천 제물포구")))
                .andExpect(jsonPath("$[*].name", hasItem("인천 영종구")))
                .andExpect(jsonPath("$[*].name", hasItem("인천 서해구")))
                .andExpect(jsonPath("$[*].name", hasItem("인천 검단구")))
                .andExpect(jsonPath("$[*].name", not(hasItem("인천 서구"))))
                .andExpect(jsonPath("$[*].name", hasItem("경기 수원시")));
    }

    @Test
    void 회원_활동_지역은_삭제돼서_저장할_수_없고_응답에도_없다() throws Exception {
        Member writer = testMembers.create("ROLE_USER");
        String bearer = testMembers.bearer(writer);

        // PUT /members/my/regions는 없어짐 (UNIV3 U1)
        setRegions(bearer, List.of(id(0))).andExpect(status().isNotFound());
        // 내 정보 수정에 regionIds를 보내도 무시
        json(put("/members/my"), bearer, Map.of("name", writer.getName(), "regionIds", List.of(id(0))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.regions").doesNotExist());

        board = new Board();
        board.setTitle("t");
        board.setContent("c");
        board.setMember(writer);
        board = boardRepository.save(board);
        mockMvc.perform(get("/boards/" + board.getBoardId()).header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.member.regions").doesNotExist());
    }
}
