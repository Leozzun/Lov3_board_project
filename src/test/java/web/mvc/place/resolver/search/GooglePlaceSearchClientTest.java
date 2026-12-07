package web.mvc.place.resolver.search;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import web.mvc.place.resolver.core.PlaceCandidate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// 7-1: Google Places Text Search 요청 형식·응답 변환 (실제 Google 호출 없음)
class GooglePlaceSearchClientTest {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GooglePlaceSearchClient client = new GooglePlaceSearchClient(builder.build(), "test-key", 5);

    @Test
    void 키와_필드_마스크를_헤더로_보내고_후보로_바꾼다() {
        server.expect(requestTo(GooglePlaceSearchClient.URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Goog-Api-Key", "test-key"))
                .andExpect(header("X-Goog-FieldMask", "places.id,places.displayName,places.formattedAddress,places.location,places.types,places.primaryType"))
                .andExpect(content().json("{\"textQuery\":\"성수동 어니언\",\"languageCode\":\"ko\",\"regionCode\":\"KR\",\"pageSize\":5}"))
                .andRespond(withSuccess("""
                        {"places":[
                          {"id":"ChIJ-onion","displayName":{"text":"어니언 성수","languageCode":"ko"},
                           "formattedAddress":"대한민국 서울특별시 성동구 아차산로9길 8","location":{"latitude":37.5446,"longitude":127.0581},
                           "types":["cafe","food","point_of_interest","establishment"],"primaryType":"cafe"},
                          {"id":"ChIJ-no-location","displayName":{"text":"좌표 없음"}}
                        ]}""", MediaType.APPLICATION_JSON));

        List<PlaceCandidate> result = client.search("성수동 어니언");

        assertThat(result).hasSize(1);   // 좌표가 없으면 거리 보정을 못 해서 제외
        PlaceCandidate c = result.get(0);
        assertThat(c.id()).isEqualTo("ChIJ-onion");
        assertThat(c.name()).isEqualTo("어니언 성수");
        assertThat(c.categoryGroupCode()).isEqualTo("CE7");
        assertThat(c.address()).contains("성동구");
        assertThat(c.lat()).isEqualTo(37.5446);
        server.verify();
    }

    @Test
    void 결과가_없으면_빈_목록() {
        server.expect(requestTo(GooglePlaceSearchClient.URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThat(client.search("없는 가게")).isEmpty();
    }

    @Test
    void 키가_없으면_요청하지_않고_SearchAuthException() {
        GooglePlaceSearchClient noKey = new GooglePlaceSearchClient(builder.build(), "  ", 5);
        assertThat(noKey.isConfigured()).isFalse();
        assertThatThrownBy(() -> noKey.search("어니언")).isInstanceOf(SearchAuthException.class).hasMessageContaining("GOOGLE_PLACES_API_KEY");
        server.verify();   // 요청 없음
    }

    @Test
    void 거부_할당량_초과는_SearchAuthException_메시지에_키와_검색어가_없다() {
        server.expect(requestTo(GooglePlaceSearchClient.URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> client.search("비밀 검색어")).isInstanceOf(SearchAuthException.class)
                .hasMessageContaining("403").hasMessageNotContaining("test-key").hasMessageNotContaining("비밀 검색어");

        server.reset();
        server.expect(requestTo(GooglePlaceSearchClient.URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> client.search("어니언")).isInstanceOf(SearchAuthException.class).hasMessageContaining("429");
    }

    @Test
    void Google_유형을_내부_카테고리_코드로() {
        assertThat(GooglePlaceSearchClient.categoryCode("coffee_shop", List.of())).isEqualTo("CE7");
        assertThat(GooglePlaceSearchClient.categoryCode("korean_restaurant", List.of())).isEqualTo("FD6");
        assertThat(GooglePlaceSearchClient.categoryCode("wine_bar", null)).isEqualTo("FD6");
        assertThat(GooglePlaceSearchClient.categoryCode("art_gallery", null)).isEqualTo("CT1");
        assertThat(GooglePlaceSearchClient.categoryCode("park", null)).isEqualTo("AT4");
        assertThat(GooglePlaceSearchClient.categoryCode("hotel", null)).isEqualTo("AD5");   // 숙박 → 관리자 화면 경고(7-3)
        // primaryType을 모르면 types에서 찾음
        assertThat(GooglePlaceSearchClient.categoryCode(null, List.of("point_of_interest", "lodging"))).isEqualTo("AD5");
        assertThat(GooglePlaceSearchClient.categoryCode("store", List.of("establishment"))).isEmpty();
    }
}
