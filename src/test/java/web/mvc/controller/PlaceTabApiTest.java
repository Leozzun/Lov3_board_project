package web.mvc.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;
import web.mvc.domain.Member;
import web.mvc.place.google.GooglePlaceDetailsClient;
import web.mvc.place.google.GooglePlaceDetailsClient.GooglePlaceDetails;
import web.mvc.support.TestMembers;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 7-4: 장소 탭 목록 필터·정렬, 장소 상세 Google 정보(로그인, 전체·회원별 하루 한도, 대체 표시), 관리자 지역·카테고리
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"google.places.limit.details=3", "google.places.limit.details-per-member=2"})
class PlaceTabApiTest {

    private static final String NAME = "테스트74장소";

    @Autowired private MockMvc mockMvc;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ObjectMapper objectMapper;
    @MockBean private GooglePlaceDetailsClient detailsClient;

    private Long seongdong;
    private Long jongno;

    @BeforeEach
    void setUp() {
        clear();
        seongdong = regionId("성동구");
        jongno = regionId("종로구");
        given(detailsClient.isConfigured()).willReturn(true);
    }

    @AfterEach
    void cleanUp() {
        clear();
        testMembers.cleanUp();
    }

    private void clear() {
        jdbcTemplate.update("DELETE FROM place WHERE place_name LIKE ?", NAME + "%");
        jdbcTemplate.update("DELETE FROM ai_daily_usage WHERE usage_date = ?", LocalDate.now());
        jdbcTemplate.update("DELETE FROM member_daily_usage WHERE usage_date = ?", LocalDate.now());
    }

    private Long regionId(String sigungu) {
        return jdbcTemplate.queryForObject("SELECT region_id FROM region WHERE sido = '서울특별시' AND sigungu = ?", Long.class, sigungu);
    }

    private Long insertPlace(String suffix, String googlePlaceId, Long regionId, String category, LocalDateTime regDate) {
        jdbcTemplate.update("INSERT INTO place (place_name, google_place_id, region_id, place_category, reg_date) VALUES (?, ?, ?, ?, ?)",
                NAME + suffix, googlePlaceId, regionId, category, regDate);
        return jdbcTemplate.queryForObject("SELECT place_id FROM place WHERE place_name = ?", Long.class, NAME + suffix);
    }

    private int memberCount(Member m) {
        List<Integer> c = jdbcTemplate.queryForList("SELECT call_count FROM member_daily_usage WHERE usage_date = ? AND member_no = ? AND feature = 'GOOGLE_DETAILS'",
                Integer.class, LocalDate.now(), m.getMemberNo());
        return c.isEmpty() ? 0 : c.get(0);
    }

    private int totalCount() {
        List<Integer> c = jdbcTemplate.queryForList("SELECT call_count FROM ai_daily_usage WHERE usage_date = ? AND feature = 'GOOGLE_DETAILS'", Integer.class, LocalDate.now());
        return c.isEmpty() ? 0 : c.get(0);
    }

    @Test
    void 목록은_관리자_전용_지역_카테고리로_거르고_최근_등록순_예전_장소는_뒤() throws Exception {
        String admin = testMembers.bearer("ROLE_ADMIN");     // UNIV3 U1: 사용자 장소 탭 삭제 → 목록·검색은 관리자 전용
        LocalDateTime now = LocalDateTime.now();
        insertPlace("A", "test-74-a", seongdong, "CAFE", now.minusDays(2));
        insertPlace("B", "test-74-b", seongdong, "FOOD", now.minusDays(1));
        insertPlace("C", null, seongdong, "CAFE", null);                   // 예전 수동 장소처럼 reg_date 없음
        insertPlace("D", null, jongno, "CAFE", now);
        insertPlace("E", null, null, null, now);                           // 지역 없음

        mockMvc.perform(get("/places/search").param("keyword", NAME).param("regionIds", seongdong.toString()).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].placeName").value(NAME + "B"))
                .andExpect(jsonPath("$[1].placeName").value(NAME + "A"))
                .andExpect(jsonPath("$[2].placeName").value(NAME + "C"))
                .andExpect(jsonPath("$[0].regionName").value("서울 성동구"))
                .andExpect(jsonPath("$[0].placeCategory").value("FOOD"))
                .andExpect(jsonPath("$[0].google").value(true))
                .andExpect(jsonPath("$[0].mapsUrl").value(org.hamcrest.Matchers.containsString("query_place_id=test-74-b")))
                .andExpect(jsonPath("$[2].google").value(false))
                .andExpect(jsonPath("$[2].mapsUrl").doesNotExist());

        mockMvc.perform(get("/places/search").param("keyword", NAME).param("regionIds", seongdong + "," + jongno).param("category", "CAFE").header("Authorization", admin))
                .andExpect(jsonPath("$[*].placeName").value(org.hamcrest.Matchers.contains(NAME + "D", NAME + "A", NAME + "C")));

        // 지역 조건 없으면 지역 없는 장소도
        mockMvc.perform(get("/places/search").param("keyword", NAME).header("Authorization", admin)).andExpect(jsonPath("$.length()").value(5));
        mockMvc.perform(get("/places").header("Authorization", admin)).andExpect(status().isOk());
        // 일반 회원·비로그인은 목록·검색 불가
        String user = testMembers.bearer("ROLE_USER");
        mockMvc.perform(get("/places").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(get("/places/search").param("keyword", NAME).header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(get("/places")).andExpect(status().isUnauthorized());
    }

    @Test
    void Google_정보는_로그인_회원만_수동_장소는_400() throws Exception {
        Long google = insertPlace("G", "test-74-g", seongdong, "CAFE", LocalDateTime.now());
        Long manual = insertPlace("M", null, seongdong, "CAFE", LocalDateTime.now());

        mockMvc.perform(get("/places/" + google + "/google")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/places/" + manual + "/google").header("Authorization", testMembers.bearer("ROLE_USER")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/places/" + google)).andExpect(status().isOk());     // 저장된 정보는 비로그인도
    }

    @Test
    void Google_정보는_Essentials_결과를_저장하지_않고_돌려준다() throws Exception {
        Long id = insertPlace("G", "test-74-g", seongdong, "CAFE", LocalDateTime.now());
        given(detailsClient.get("test-74-g")).willReturn(Optional.of(new GooglePlaceDetails("test-74-g", "서울특별시 성동구 아차산로9길 8", 37.5, 127.05, List.of("cafe"))));
        Member member = testMembers.create("ROLE_USER");

        mockMvc.perform(get("/places/" + id + "/google").header("Authorization", testMembers.bearer(member)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.address").value("서울특별시 성동구 아차산로9길 8"))
                .andExpect(jsonPath("$.mapsUrl").value(org.hamcrest.Matchers.containsString("query_place_id=test-74-g")));

        assertThat(memberCount(member)).isEqualTo(1);
        assertThat(totalCount()).isEqualTo(1);
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT place_name, place_info FROM place WHERE place_id = ?", id);
        assertThat(row.get("place_name")).isEqualTo(NAME + "G");
        assertThat(row.get("place_info")).isNull();     // 주소를 저장하지 않음
    }

    @Test
    void 회원별_상한을_넘으면_그_사람만_대체_표시하고_전체_한도는_깎지_않는다() throws Exception {
        Long id = insertPlace("G", "test-74-g", seongdong, "CAFE", LocalDateTime.now());
        given(detailsClient.get(anyString())).willReturn(Optional.of(new GooglePlaceDetails("test-74-g", "주소", 37.5, 127.05, List.of())));
        Member a = testMembers.create("ROLE_USER");
        Member b = testMembers.create("ROLE_USER");

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/places/" + id + "/google").header("Authorization", testMembers.bearer(a))).andExpect(jsonPath("$.available").value(true));
        }
        // a의 세 번째: 개인 상한(2) → MEMBER_LIMIT, 전체는 2 그대로
        mockMvc.perform(get("/places/" + id + "/google").header("Authorization", testMembers.bearer(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value("MEMBER_LIMIT"))
                .andExpect(jsonPath("$.address").doesNotExist())
                .andExpect(jsonPath("$.mapsUrl").exists());
        assertThat(totalCount()).isEqualTo(2);

        // b는 볼 수 있음 → 전체 3 (한도 3) → b의 다음은 전체 한도
        mockMvc.perform(get("/places/" + id + "/google").header("Authorization", testMembers.bearer(b))).andExpect(jsonPath("$.available").value(true));
        mockMvc.perform(get("/places/" + id + "/google").header("Authorization", testMembers.bearer(b)))
                .andExpect(jsonPath("$.reason").value("DAILY_LIMIT"));
        assertThat(totalCount()).isEqualTo(3);
    }

    @Test
    void Google_오류_없는_장소_키_없음은_대체_표시() throws Exception {
        Long id = insertPlace("G", "test-74-g", seongdong, "CAFE", LocalDateTime.now());
        String user = testMembers.bearer("ROLE_USER");

        given(detailsClient.get("test-74-g")).willReturn(Optional.empty());
        mockMvc.perform(get("/places/" + id + "/google").header("Authorization", user)).andExpect(jsonPath("$.reason").value("NOT_FOUND"));

        given(detailsClient.get("test-74-g")).willThrow(new ResourceAccessException("timeout"));
        mockMvc.perform(get("/places/" + id + "/google").header("Authorization", user))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reason").value("FAILED"));

        clear();
        id = insertPlace("G", "test-74-g", seongdong, "CAFE", LocalDateTime.now());
        given(detailsClient.isConfigured()).willReturn(false);
        mockMvc.perform(get("/places/" + id + "/google").header("Authorization", user)).andExpect(jsonPath("$.reason").value("NOT_CONFIGURED"));
        assertThat(totalCount()).isZero();     // 키가 없으면 횟수도 안 셈
    }

    private String placeBody(String name, Long regionId, String category) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("placeName", name);
        body.put("placeInfo", "설명");
        body.put("regionId", regionId);
        body.put("placeCategory", category);
        return objectMapper.writeValueAsString(body);
    }

    @Test
    void 관리자_등록_수정에_지역_카테고리() throws Exception {
        String admin = testMembers.bearer(testMembers.create("ROLE_ADMIN"));
        mockMvc.perform(post("/places").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(placeBody(NAME + "N", seongdong, "BAR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.regionId").value(seongdong))
                .andExpect(jsonPath("$.placeCategory").value("BAR"));
        Long id = jdbcTemplate.queryForObject("SELECT place_id FROM place WHERE place_name = ?", Long.class, NAME + "N");

        mockMvc.perform(put("/places/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(placeBody(NAME + "N", null, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regionId").doesNotExist())
                .andExpect(jsonPath("$.placeCategory").doesNotExist());
        mockMvc.perform(put("/places/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(placeBody(NAME + "N", seongdong, "HOTEL")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/places/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(placeBody(NAME + "N", 999999L, "CAFE")))
                .andExpect(status().isBadRequest());
        verify(detailsClient, never()).get(anyString());
    }
}
