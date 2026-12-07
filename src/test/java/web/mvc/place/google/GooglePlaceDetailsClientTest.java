package web.mvc.place.google;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import web.mvc.place.resolver.search.SearchAuthException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// 7-2: Place Details는 Essentials 필드만, 지도 링크는 place_id URL (실제 Google 호출 없음)
class GooglePlaceDetailsClientTest {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GooglePlaceDetailsClient client = new GooglePlaceDetailsClient(builder.build(), "test-key");

    @Test
    void Essentials_필드만_요청한다() {
        // 이름(displayName)·지도 링크(googleMapsUri)는 Pro 등급이라 넣지 않음
        assertThat(GooglePlaceDetailsClient.FIELD_MASK.split(","))
                .containsExactlyInAnyOrder("id", "formattedAddress", "location", "types")
                .doesNotContain("displayName", "googleMapsUri", "rating", "photos");

        server.expect(requestTo("https://places.googleapis.com/v1/places/ChIJ-onion?languageCode=ko&regionCode=KR"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Goog-Api-Key", "test-key"))
                .andExpect(header("X-Goog-FieldMask", "id,formattedAddress,location,types"))
                .andRespond(withSuccess("""
                        {"id":"ChIJ-onion","formattedAddress":"서울특별시 성동구 아차산로9길 8",
                         "location":{"latitude":37.5446,"longitude":127.0581},"types":["cafe","food"]}""", MediaType.APPLICATION_JSON));

        GooglePlaceDetailsClient.GooglePlaceDetails d = client.get("ChIJ-onion").orElseThrow();
        assertThat(d.address()).isEqualTo("서울특별시 성동구 아차산로9길 8");
        assertThat(d.lat()).isEqualTo(37.5446);
        assertThat(d.types()).contains("cafe");
        server.verify();
    }

    @Test
    void 없는_장소는_빈_값_키_문제는_SearchAuthException() {
        server.expect(requestTo("https://places.googleapis.com/v1/places/gone?languageCode=ko&regionCode=KR")).andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThat(client.get("gone")).isEmpty();

        server.reset();
        server.expect(requestTo("https://places.googleapis.com/v1/places/x?languageCode=ko&regionCode=KR")).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> client.get("x")).isInstanceOf(SearchAuthException.class).hasMessageNotContaining("test-key");

        assertThatThrownBy(() -> new GooglePlaceDetailsClient(builder.build(), "").get("x")).isInstanceOf(SearchAuthException.class);
    }

    @Test
    void 지도_링크는_공식_Maps_URL_형식() {
        assertThat(GoogleMapsLinks.place("어니언 성수", "ChIJ-onion"))
                .isEqualTo("https://www.google.com/maps/search/?api=1&query=%EC%96%B4%EB%8B%88%EC%96%B8%20%EC%84%B1%EC%88%98&query_place_id=ChIJ-onion");
        assertThat(GoogleMapsLinks.place(null, "ChIJ-x")).contains("query=place&query_place_id=ChIJ-x");
    }
}
