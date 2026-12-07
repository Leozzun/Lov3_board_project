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
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import web.mvc.ai.AiFeature;
import web.mvc.ai.AiUsageLimiter;
import web.mvc.domain.Member;
import web.mvc.place.google.GoogleApi;
import web.mvc.place.google.GooglePlacesUsageLimiter;
import web.mvc.place.resolver.core.PlaceCandidate;
import web.mvc.place.resolver.search.PlaceSearchClient;
import web.mvc.place.resolver.search.SearchAuthException;
import web.mvc.support.TestMembers;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 7-2: 관리자 장소 추출·직접 검색·확정 (Lambda·Google은 Mock, 하루 제한은 로컬 MySQL)
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "google.places.limit.text-search=3")
class AdminPlaceApiTest {

    private static final String ID_PREFIX = "test-7-2-";

    @Autowired private MockMvc mockMvc;
    @Autowired private TestMembers testMembers;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private GooglePlacesUsageLimiter googleLimiter;
    @Autowired private AiUsageLimiter aiLimiter;
    @MockBean private LambdaClient lambdaClient;
    @MockBean private PlaceSearchClient searchClient;

    private String admin;

    @BeforeEach
    void setUp() {
        clear();
        admin = testMembers.bearer(testMembers.create("ROLE_ADMIN"));
        given(searchClient.isConfigured()).willReturn(true);
    }

    @AfterEach
    void cleanUp() {
        clear();
        testMembers.cleanUp();
    }

    private void clear() {
        jdbcTemplate.update("DELETE FROM place WHERE google_place_id LIKE ?", ID_PREFIX + "%");
        jdbcTemplate.update("DELETE FROM ai_daily_usage WHERE usage_date = ?", LocalDate.now());
    }

    private Long regionId(String sido, String sigungu) {
        return jdbcTemplate.queryForObject("SELECT region_id FROM region WHERE sido = ? AND sigungu = ?", Long.class, sido, sigungu);
    }

    private int count(String feature) {
        List<Integer> c = jdbcTemplate.queryForList("SELECT call_count FROM ai_daily_usage WHERE usage_date = ? AND feature = ?",
                Integer.class, LocalDate.now(), feature);
        return c.isEmpty() ? 0 : c.get(0);
    }

    // Lambda가 모델 출력(text)을 코드블록으로 감싸서 돌려줌 (실측 모양)
    private void lambdaExtracts(String placesJson) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("text", "```json\n" + placesJson + "\n```", "inputTokens", 700, "outputTokens", 120));
        String envelope = objectMapper.writeValueAsString(Map.of("statusCode", 200, "body", body));
        given(lambdaClient.invoke(any(InvokeRequest.class)))
                .willReturn(InvokeResponse.builder().statusCode(200).payload(SdkBytes.fromUtf8String(envelope)).build());
    }

    private static PlaceCandidate onion() {
        return new PlaceCandidate(ID_PREFIX + "onion", "어니언 성수", "CE7", "cafe", "대한민국 서울특별시 성동구 아차산로9길 8", "",
                37.5446, 127.0581, "", "");
    }

    private String extractBody(String text) throws Exception {
        return objectMapper.writeValueAsString(Map.of("text", text));
    }

    @Test
    void 관리자만() throws Exception {
        String user = testMembers.bearer("ROLE_USER");
        mockMvc.perform(post("/admin/places/extract").header("Authorization", user).contentType(MediaType.APPLICATION_JSON).content(extractBody("글")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/places/google-search").param("query", "어니언").header("Authorization", user)).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/places/confirm").header("Authorization", user).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void 추출하면_신뢰도와_후보_지역_추천_지도_링크를_돌려주고_검색어마다_한도를_센다() throws Exception {
        lambdaExtracts("{\"overall_region\":\"성수\",\"places\":[{\"name\":\"어니언\",\"region\":\"성수동\",\"category\":\"카페\",\"evidence\":\"어니언 갔다가\"}]}");
        given(searchClient.search(anyString())).willReturn(List.of(onion()));

        mockMvc.perform(post("/admin/places/extract").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(extractBody("성수동 어니언 갔다가 서울숲")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallRegion").value("성수"))
                .andExpect(jsonPath("$.items[0].name").value("어니언"))
                .andExpect(jsonPath("$.items[0].confidence").value("HIGH"))
                .andExpect(jsonPath("$.items[0].searchLimited").value(false))
                .andExpect(jsonPath("$.items[0].candidates[0].googlePlaceId").value(ID_PREFIX + "onion"))
                .andExpect(jsonPath("$.items[0].candidates[0].lodging").value(false))
                .andExpect(jsonPath("$.items[0].candidates[0].suggestedRegionId").value(regionId("서울특별시", "성동구")))
                .andExpect(jsonPath("$.items[0].candidates[0].suggestedCategory").value("CAFE"))
                .andExpect(jsonPath("$.items[0].candidates[0].registeredPlaceId").doesNotExist())
                .andExpect(jsonPath("$.items[0].candidates[0].mapsUrl").value(
                        "https://www.google.com/maps/search/?api=1&query=%EC%96%B4%EB%8B%88%EC%96%B8%20%EC%84%B1%EC%88%98&query_place_id=" + ID_PREFIX + "onion"));

        assertThat(count("GOOGLE_TEXT_SEARCH")).isEqualTo(2);    // "성수동 어니언", "어니언"
        assertThat(count("PLACE_EXTRACT")).isEqualTo(1);
    }

    @Test
    void 검색_한도가_모자라면_가능한_만큼만_검색하고_나머지는_LOW() throws Exception {
        lambdaExtracts("{\"places\":[{\"name\":\"어니언\",\"region\":\"성수동\"},{\"name\":\"서울숲\",\"region\":\"성수동\"},"
                + "{\"name\":\"대림창고\",\"region\":\"성수동\"},{\"name\":\"할아버지공장\",\"region\":\"성수동\"}]}");
        given(searchClient.search(anyString())).willReturn(List.of());

        // 한도 3 (TestPropertySource): 장소 4곳의 첫 검색어 중 3개만
        mockMvc.perform(post("/admin/places/extract").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(extractBody("글")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].confidence").value("LOW"))     // 첫 검색어만 보내고 결과 없음 → 다 찾아본 게 아니라 LOW
                .andExpect(jsonPath("$.items[0].searchLimited").value(true))
                .andExpect(jsonPath("$.items[3].confidence").value("LOW"))
                .andExpect(jsonPath("$.items[3].searchLimited").value(true));
        assertThat(count("GOOGLE_TEXT_SEARCH")).isEqualTo(3);

        // 한도를 다 쓰면 직접 검색도 429
        mockMvc.perform(get("/admin/places/google-search").param("query", "어니언").header("Authorization", admin))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void Google_키가_없으면_AI를_부르지_않고_503() throws Exception {
        given(searchClient.isConfigured()).willReturn(false);

        mockMvc.perform(post("/admin/places/extract").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(extractBody("글")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Google 장소 검색이 설정되지 않아 지금은 사용할 수 없어요."));
        verify(lambdaClient, never()).invoke(any(InvokeRequest.class));
        mockMvc.perform(get("/admin/places/google-search").param("query", "어니언").header("Authorization", admin))
                .andExpect(status().isServiceUnavailable());
        mockMvc.perform(get("/admin/places/google-status").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(false))
                .andExpect(jsonPath("$.textSearchLimit").value(3))
                .andExpect(jsonPath("$.detailsLimit").value(300));
    }

    @Test
    void AI_실패와_Google_거부는_안내_메시지로() throws Exception {
        given(lambdaClient.invoke(any(InvokeRequest.class))).willReturn(InvokeResponse.builder().statusCode(200)
                .payload(SdkBytes.fromUtf8String("{\"statusCode\":502,\"body\":\"{\\\"error\\\":\\\"BEDROCK_ERROR\\\"}\"}")).build());
        mockMvc.perform(post("/admin/places/extract").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(extractBody("글")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("지금은 AI 기능을 사용할 수 없어요. 잠시 후 다시 시도해 주세요."));

        lambdaExtracts("{\"places\":[{\"name\":\"어니언\"}]}");
        given(searchClient.search(anyString())).willThrow(new SearchAuthException("Google Places API가 요청을 거부했어요 (HTTP 403)."));
        mockMvc.perform(post("/admin/places/extract").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(extractBody("글")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Google Places API가 요청을 거부했어요 (HTTP 403)."));

        mockMvc.perform(post("/admin/places/extract").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(extractBody("  ")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/admin/places/extract").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(extractBody("가".repeat(6001))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 직접_검색은_검색어_1개에_1회() throws Exception {
        given(searchClient.search("어니언 성수")).willReturn(List.of(onion()));

        mockMvc.perform(get("/admin/places/google-search").param("query", " 어니언 성수 ").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].googlePlaceId").value(ID_PREFIX + "onion"))
                .andExpect(jsonPath("$[0].score").doesNotExist());
        assertThat(count("GOOGLE_TEXT_SEARCH")).isEqualTo(1);
    }

    private String confirmBody(String googlePlaceId, String name, Long regionId, String category, Boolean publicConfirmed) throws Exception {
        Map<String, Object> item = new java.util.HashMap<>();
        item.put("googlePlaceId", googlePlaceId);
        item.put("placeName", name);
        item.put("regionId", regionId);
        item.put("placeCategory", category);
        item.put("publicConfirmed", publicConfirmed);
        item.put("placeInfo", "  성수 대표 카페  ");
        return objectMapper.writeValueAsString(Map.of("places", List.of(item)));
    }

    @Test
    void 공개_장소_확인이_true가_아니면_거부() throws Exception {
        Long seongdong = regionId("서울특별시", "성동구");
        for (Boolean value : new Boolean[]{null, false}) {
            mockMvc.perform(post("/admin/places/confirm").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                            .content(confirmBody(ID_PREFIX + "onion", "어니언 성수", seongdong, "CAFE", value)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("공개 장소인지 확인해 주세요. (숙박업소·개인 공간은 등록할 수 없어요)"));
        }
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM place WHERE google_place_id LIKE ?", Integer.class, ID_PREFIX + "%")).isZero();
    }

    @Test
    void 확정하면_place_id와_관리자가_확인한_이름만_저장하고_같은_장소는_재사용() throws Exception {
        Long seongdong = regionId("서울특별시", "성동구");
        mockMvc.perform(post("/admin/places/confirm").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(ID_PREFIX + "onion", " 어니언 ", seongdong, "CAFE", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].created").value(true))
                .andExpect(jsonPath("$[0].placeName").value("어니언"));

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT place_name, place_img, place_info, region_id, place_category, member_no, reg_date FROM place WHERE google_place_id = ?", ID_PREFIX + "onion");
        assertThat(row.get("place_name")).isEqualTo("어니언");
        assertThat(row.get("place_img")).isNull();       // Google 사진은 저장하지 않음
        assertThat(row.get("place_info")).isEqualTo("성수 대표 카페");   // 관리자가 쓴 설명 (Google 데이터 아님)
        assertThat(((Number) row.get("region_id")).longValue()).isEqualTo(seongdong);
        assertThat(row.get("place_category")).isEqualTo("CAFE");
        assertThat(row.get("member_no")).isNotNull();
        assertThat(row.get("reg_date")).isNotNull();

        // 같은 place_id 다시 확정 → 재사용 (이름 안 바뀜), 후보에는 "이미 등록됨"
        mockMvc.perform(post("/admin/places/confirm").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(ID_PREFIX + "onion", "다른 이름", seongdong, "FOOD", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].created").value(false))
                .andExpect(jsonPath("$[0].placeName").value("어니언"));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM place WHERE google_place_id = ?", Integer.class, ID_PREFIX + "onion")).isEqualTo(1);

        given(searchClient.search("어니언")).willReturn(List.of(onion()));
        Long placeId = jdbcTemplate.queryForObject("SELECT place_id FROM place WHERE google_place_id = ?", Long.class, ID_PREFIX + "onion");
        mockMvc.perform(get("/admin/places/google-search").param("query", "어니언").header("Authorization", admin))
                .andExpect(jsonPath("$[0].registeredPlaceId").value(placeId));
    }

    @Test
    void 확정_입력_검사_하나라도_틀리면_전부_저장_안_함() throws Exception {
        Long seongdong = regionId("서울특별시", "성동구");
        String[][] bad = {
                {ID_PREFIX + "a", "", "CAFE"},             // 이름 없음
                {ID_PREFIX + "a", "어니언", "HOTEL"},      // 없는 카테고리
                {"bad id!", "어니언", "CAFE"},             // place_id 형식
        };
        for (String[] b : bad) {
            mockMvc.perform(post("/admin/places/confirm").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                            .content(confirmBody(b[0], b[1], seongdong, b[2], true)))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post("/admin/places/confirm").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(confirmBody(ID_PREFIX + "a", "어니언", null, "CAFE", true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("지역을 골라 주세요."));

        Map<String, Object> ok = Map.of("googlePlaceId", ID_PREFIX + "ok", "placeName", "괜찮은 곳", "regionId", seongdong, "placeCategory", "CAFE", "publicConfirmed", true);
        Map<String, Object> notPublic = Map.of("googlePlaceId", ID_PREFIX + "hotel", "placeName", "호텔", "regionId", seongdong, "placeCategory", "ETC", "publicConfirmed", false);
        mockMvc.perform(post("/admin/places/confirm").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("places", List.of(ok, notPublic)))))
                .andExpect(status().isBadRequest());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM place WHERE google_place_id LIKE ?", Integer.class, ID_PREFIX + "%")).isZero();
    }

    @Test
    void Google_횟수는_AI_전체_한도에_들어가지_않는다() {
        jdbcTemplate.update("INSERT INTO ai_daily_usage (usage_date, feature, call_count) VALUES (?, 'GOOGLE_TEXT_SEARCH', 5000)", LocalDate.now());
        assertThat(aiLimiter.tryAcquire(AiFeature.PLACE_EXTRACT)).isTrue();
        assertThat(googleLimiter.tryAcquire(GoogleApi.GOOGLE_TEXT_SEARCH)).isFalse();
        assertThat(googleLimiter.tryAcquire(GoogleApi.GOOGLE_DETAILS)).isTrue();
        assertThat(googleLimiter.todayCount(GoogleApi.GOOGLE_DETAILS)).isEqualTo(1);
    }
}
