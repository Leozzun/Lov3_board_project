package web.mvc.place.google;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import web.mvc.place.google.GoogleMeetingPlacesClient.LatLng;
import web.mvc.place.resolver.search.SearchAuthException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// U5-3: 요금 등급이 오르지 않게 필드를 최소로 요청하는지 (실제 Google 호출 없음)
class GoogleMeetingPlacesClientTest {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GoogleMeetingPlacesClient client = new GoogleMeetingPlacesClient(builder.build(), "test-key");

    @Test
    void 필드는_최소로_평점_사진_주소는_필요한_곳에만() {
        // 추천 후보: rating·userRatingCount 때문에 Nearby Search Enterprise (월 1,000건 무료). 이름·주소·리뷰 본문은 받지 않음
        assertThat(GoogleMeetingPlacesClient.MASK_NEARBY).isEqualTo("places.id,places.rating,places.userRatingCount,places.photos");
        assertThat(GoogleMeetingPlacesClient.MASK_NEARBY).doesNotContain("reviews", "openingHours", "displayName", "formattedAddress");
        assertThat(GoogleMeetingPlacesClient.MASK_LOCATION).isEqualTo("location");                         // Details Essentials
        assertThat(GoogleMeetingPlacesClient.MASK_PHOTOS).isEqualTo("photos");                             // Details IDs Only
        for (String mask : new String[]{GoogleMeetingPlacesClient.MASK_TEXT, GoogleMeetingPlacesClient.MASK_INFO}) {
            assertThat(mask).doesNotContain("rating", "userRatingCount", "photos", "reviews", "openingHours");   // Enterprise 필드 없음
        }
    }

    @Test
    void 추천_카페_후보는_cafe만_인기순_20곳_학교_반경() {
        server.expect(requestTo("https://places.googleapis.com/v1/places:searchNearby"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Goog-Api-Key", "test-key"))
                .andExpect(header("X-Goog-FieldMask", "places.id,places.rating,places.userRatingCount,places.photos"))
                .andExpect(jsonPath("$.includedTypes[0]").value("cafe"))
                .andExpect(jsonPath("$.maxResultCount").value(20))
                .andExpect(jsonPath("$.rankPreference").value("POPULARITY"))
                .andExpect(jsonPath("$.locationRestriction.circle.radius").value(1000.0))
                .andExpect(jsonPath("$.locationRestriction.circle.center.latitude").value(37.45))
                .andRespond(withSuccess("""
                        {"places":[{"id":"ChIJa","rating":4.5,"userRatingCount":120,"photos":[{"name":"places/ChIJa/photos/p1"}]},{"id":"ChIJb"}]}""", MediaType.APPLICATION_JSON));
        assertThat(client.nearbyCafes(new LatLng(37.45, 127.16), 1000, 20)).containsExactly(
                new GoogleMeetingPlacesClient.CafeCandidate("ChIJa", 4.5, 120, true),
                new GoogleMeetingPlacesClient.CafeCandidate("ChIJb", null, null, false));
        server.verify();
    }

    @Test
    void 카페_검색은_cafe만_학교_근처_먼저() {
        server.expect(requestTo("https://places.googleapis.com/v1/places:searchText"))
                .andExpect(header("X-Goog-FieldMask", "places.id,places.displayName,places.formattedAddress"))
                .andExpect(jsonPath("$.textQuery").value("스타벅스"))
                .andExpect(jsonPath("$.includedType").value("cafe"))
                .andExpect(jsonPath("$.strictTypeFiltering").value(true))
                .andExpect(jsonPath("$.locationBias.circle.radius").value(2000.0))
                .andRespond(withSuccess("""
                        {"places":[{"id":"ChIJs","displayName":{"text":"스타벅스"},"formattedAddress":"성남시"}]}""", MediaType.APPLICATION_JSON));
        assertThat(client.searchText("스타벅스", "cafe", new LatLng(37.45, 127.16), 2000, 5)).first()
                .satisfies(h -> assertThat(h.address()).isEqualTo("성남시"));
        server.verify();
    }

    @Test
    void 사진은_이름을_받고_주소만_받음_작성자_포함() {
        server.expect(requestTo("https://places.googleapis.com/v1/places/ChIJa?languageCode=ko&regionCode=KR"))
                .andExpect(header("X-Goog-FieldMask", "photos"))
                .andRespond(withSuccess("""
                        {"photos":[{"name":"places/ChIJa/photos/P1","authorAttributions":[{"displayName":"작성자","uri":"https://maps.google.com/c/1"}]}]}""",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://places.googleapis.com/v1/places/ChIJa/photos/P1/media?maxWidthPx=640&skipHttpRedirect=true"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"name\":\"x\",\"photoUri\":\"https://lh3.googleusercontent.com/a\"}", MediaType.APPLICATION_JSON));
        var photo = client.photo("ChIJa", 640).orElseThrow();
        assertThat(photo.photoUri()).isEqualTo("https://lh3.googleusercontent.com/a");
        assertThat(photo.attributions()).extracting(GoogleMeetingPlacesClient.Attribution::displayName).containsExactly("작성자");
        server.verify();
    }

    @Test
    void 키_문제는_SearchAuthException_없는_장소는_빈_값_키_없으면_호출_안_함() {
        server.expect(requestTo("https://places.googleapis.com/v1/places/gone?languageCode=ko&regionCode=KR")).andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThat(client.info("gone")).isEmpty();
        server.reset();
        server.expect(requestTo("https://places.googleapis.com/v1/places:searchNearby")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> client.nearbyCafes(new LatLng(1, 2), 1000, 3)).isInstanceOf(SearchAuthException.class).hasMessageNotContaining("test-key");
        assertThatThrownBy(() -> new GoogleMeetingPlacesClient(builder.build(), " ").location("x")).isInstanceOf(SearchAuthException.class);
    }
}
