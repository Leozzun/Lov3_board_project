package web.mvc.place.google;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import web.mvc.place.resolver.search.SearchAuthException;

import java.util.List;
import java.util.Optional;

/**
 * Google Places API (New) Place Details (빈 정의는 PlaceResolverConfig, 사용은 7-4 장소 탭)
 * - 필드 마스크는 Essentials 등급만: id(IDs Only), formattedAddress, location, types
 *   (하나라도 상위 등급 필드가 있으면 그 등급으로 청구. displayName·googleMapsUri는 Pro라 요청하지 않음 → 이름은 place_name, 지도 링크는 GoogleMapsLinks)
 * - 받은 값은 응답에만 쓰고 저장하지 않음. 하루 제한(GOOGLE_DETAILS)은 호출하는 쪽에서 먼저 차감
 */
public class GooglePlaceDetailsClient {

    static final String URL = "https://places.googleapis.com/v1/places/{placeId}?languageCode=ko&regionCode=KR";
    static final String FIELD_MASK = "id,formattedAddress,location,types";

    private final RestClient restClient;
    private final String apiKey;

    public GooglePlaceDetailsClient(RestClient restClient, String apiKey) {
        this.restClient = restClient;
        this.apiKey = apiKey == null ? "" : apiKey.strip();
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    /** 없는(삭제된) 장소면 빈 값. 키 문제·할당량 초과는 SearchAuthException */
    public Optional<GooglePlaceDetails> get(String googlePlaceId) {
        if (!isConfigured()) {
            throw new SearchAuthException("Google Places API 키가 설정되지 않았어요. (GOOGLE_PLACES_API_KEY)");
        }
        DetailsResponse body;
        try {
            body = restClient.get()
                    .uri(URL, googlePlaceId)
                    .header("X-Goog-Api-Key", apiKey)
                    .header("X-Goog-FieldMask", FIELD_MASK)
                    .retrieve()
                    .body(DetailsResponse.class);
        } catch (RestClientResponseException e) {
            int code = e.getStatusCode().value();
            if (code == 404) {
                return Optional.empty();
            }
            if (code == 401 || code == 403 || code == 429) {
                throw new SearchAuthException("Google Places API를 사용할 수 없어요 (HTTP " + code + ").");
            }
            throw e;
        }
        if (body == null || body.id() == null) {
            return Optional.empty();
        }
        return Optional.of(new GooglePlaceDetails(
                body.id(),
                body.formattedAddress() == null ? "" : body.formattedAddress(),
                body.location() == null ? null : body.location().latitude(),
                body.location() == null ? null : body.location().longitude(),
                body.types() == null ? List.of() : body.types()));
    }

    public record GooglePlaceDetails(String googlePlaceId, String address, Double lat, Double lng, List<String> types) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DetailsResponse(String id, String formattedAddress, LatLng location, List<String> types) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LatLng(double latitude, double longitude) {
    }
}
