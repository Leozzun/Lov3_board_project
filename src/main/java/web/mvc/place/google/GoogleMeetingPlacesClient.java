package web.mvc.place.google;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import web.mvc.place.resolver.search.SearchAuthException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 미팅 카페·학교 위치용 Google Places (New) 호출 (U5-3, SPEC 9-7·19). 받은 값은 저장하지 않고 바로 화면에 넘김 (place_id만 저장)
 * 필드는 최소로 (요금 등급):
 * - 학교 위치: Details `location` → Essentials
 * - 추천 카페 후보: Nearby Search `places.id,places.rating,places.userRatingCount,places.photos` → Enterprise (rating·userRatingCount 때문,
 *   월 1,000건 무료). 최대 20곳 인기순. 평점·리뷰 수·사진 여부는 고를 때만 쓰고 저장하지 않음 (CafePicker)
 * - 카페·학교 검색: Text Search `places.id,places.displayName,places.formattedAddress` → Pro
 * - 카페 카드: Details `id,displayName,formattedAddress,googleMapsUri` → Pro
 * - 사진: Details `photos` → IDs Only(무료) + Place Photos `media?skipHttpRedirect=true` → Place Details Photos (1장 = 1회)
 * 키 문제·할당량 초과(401·403·429)는 SearchAuthException, 없는 장소(404)는 빈 값
 */
public class GoogleMeetingPlacesClient {

    static final String BASE = "https://places.googleapis.com/v1/";
    static final String DETAILS_URL = BASE + "places/{placeId}?languageCode=ko&regionCode=KR";
    static final String NEARBY_URL = BASE + "places:searchNearby";
    static final String TEXT_URL = BASE + "places:searchText";
    static final String MASK_LOCATION = "location";
    static final String MASK_NEARBY = "places.id,places.rating,places.userRatingCount,places.photos";
    static final String MASK_TEXT = "places.id,places.displayName,places.formattedAddress";
    static final String MASK_INFO = "id,displayName,formattedAddress,googleMapsUri";
    static final String MASK_PHOTOS = "photos";

    private final RestClient restClient;
    private final String apiKey;

    public GoogleMeetingPlacesClient(RestClient restClient, String apiKey) {
        this.restClient = restClient;
        this.apiKey = apiKey == null ? "" : apiKey.strip();
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    public record LatLng(double latitude, double longitude) {
    }

    public record PlaceHit(String placeId, String name, String address) {
    }

    // 추천 카페 후보 (저장하지 않음)
    public record CafeCandidate(String placeId, Double rating, Integer userRatingCount, boolean hasPhoto) {
    }

    public record PlaceInfo(String placeId, String name, String address, String mapsUri) {
    }

    public record Attribution(String displayName, String uri) {
    }

    public record Photo(String photoUri, List<Attribution> attributions) {
    }

    public Optional<LatLng> location(String placeId) {
        DetailsBody b = details(placeId, MASK_LOCATION);
        return b == null || b.location() == null ? Optional.empty() : Optional.of(b.location());
    }

    // 학교 근처 카페 후보 (인기순 POPULARITY, 최대 20곳)
    public List<CafeCandidate> nearbyCafes(LatLng center, double radiusMeters, int max) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("includedTypes", List.of("cafe"));
        body.put("maxResultCount", max);
        body.put("rankPreference", "POPULARITY");
        body.put("languageCode", "ko");
        body.put("regionCode", "KR");
        body.put("locationRestriction", Map.of("circle", circle(center, radiusMeters)));
        SearchBody b = post(NEARBY_URL, MASK_NEARBY, body);
        if (b == null || b.places() == null) return List.of();
        return b.places().stream().filter(p -> p.id() != null)
                .map(p -> new CafeCandidate(p.id(), p.rating(), p.userRatingCount(), p.photos() != null && !p.photos().isEmpty())).toList();
    }

    // 글자로 찾기. includedType이 있으면 그 종류만(cafe), center가 있으면 그 근처 먼저
    public List<PlaceHit> searchText(String query, String includedType, LatLng center, double radiusMeters, int max) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("textQuery", query);
        body.put("pageSize", max);
        body.put("languageCode", "ko");
        body.put("regionCode", "KR");
        if (includedType != null) {
            body.put("includedType", includedType);
            body.put("strictTypeFiltering", true);
        }
        if (center != null) body.put("locationBias", Map.of("circle", circle(center, radiusMeters)));
        return hits(post(TEXT_URL, MASK_TEXT, body));
    }

    public Optional<PlaceInfo> info(String placeId) {
        DetailsBody b = details(placeId, MASK_INFO);
        if (b == null || b.id() == null) return Optional.empty();
        return Optional.of(new PlaceInfo(b.id(), b.displayName() == null ? null : b.displayName().text(), b.formattedAddress(), b.googleMapsUri()));
    }

    // 대표 사진 1장: 사진 이름(photos, 무료) → 사진 주소(photoUri, 1회). 사진 이름·주소는 저장하지 않음
    public Optional<Photo> photo(String placeId, int maxWidthPx) {
        DetailsBody b = details(placeId, MASK_PHOTOS);
        if (b == null || b.photos() == null || b.photos().isEmpty()) return Optional.empty();
        PhotoBody p = b.photos().get(0);
        MediaBody media;
        try {
            media = restClient.get()
                    .uri(BASE + p.name() + "/media?maxWidthPx={w}&skipHttpRedirect=true", maxWidthPx)
                    .header("X-Goog-Api-Key", apiKey)
                    .retrieve()
                    .body(MediaBody.class);
        } catch (RestClientResponseException e) {
            throw translate(e);
        }
        if (media == null || media.photoUri() == null) return Optional.empty();
        List<Attribution> attributions = new ArrayList<>();
        if (p.authorAttributions() != null) {
            p.authorAttributions().forEach(a -> attributions.add(new Attribution(a.displayName(), a.uri())));
        }
        return Optional.of(new Photo(media.photoUri(), attributions));
    }

    private DetailsBody details(String placeId, String mask) {
        requireKey();
        try {
            return restClient.get()
                    .uri(DETAILS_URL, placeId)
                    .header("X-Goog-Api-Key", apiKey)
                    .header("X-Goog-FieldMask", mask)
                    .retrieve()
                    .body(DetailsBody.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) return null;
            throw translate(e);
        }
    }

    private SearchBody post(String url, String mask, Map<String, Object> body) {
        requireKey();
        try {
            return restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Goog-Api-Key", apiKey)
                    .header("X-Goog-FieldMask", mask)
                    .body(body)
                    .retrieve()
                    .body(SearchBody.class);
        } catch (RestClientResponseException e) {
            throw translate(e);
        }
    }

    private void requireKey() {
        if (!isConfigured()) throw new SearchAuthException("Google Places API 키가 설정되지 않았어요. (GOOGLE_PLACES_API_KEY)");
    }

    private static RuntimeException translate(RestClientResponseException e) {
        int code = e.getStatusCode().value();
        if (code == 401 || code == 403 || code == 429) {
            return new SearchAuthException("Google Places API를 사용할 수 없어요 (HTTP " + code + ").");
        }
        return e;
    }

    private static Map<String, Object> circle(LatLng c, double radius) {
        return Map.of("center", Map.of("latitude", c.latitude(), "longitude", c.longitude()), "radius", radius);
    }

    private static List<PlaceHit> hits(SearchBody b) {
        if (b == null || b.places() == null) return List.of();
        return b.places().stream().filter(p -> p.id() != null)
                .map(p -> new PlaceHit(p.id(), p.displayName() == null ? null : p.displayName().text(), p.formattedAddress())).toList();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Text(String text) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AttributionBody(String displayName, String uri) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PhotoBody(String name, List<AttributionBody> authorAttributions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DetailsBody(String id, Text displayName, String formattedAddress, String googleMapsUri, LatLng location, List<PhotoBody> photos,
                       Double rating, Integer userRatingCount) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchBody(List<DetailsBody> places) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record MediaBody(String photoUri) {
    }
}
