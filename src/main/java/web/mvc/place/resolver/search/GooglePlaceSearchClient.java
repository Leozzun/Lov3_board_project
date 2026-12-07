package web.mvc.place.resolver.search;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import web.mvc.place.resolver.core.PlaceCandidate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Google Places API (New) Text Search → 후보 장소 (빈 정의는 PlaceResolverConfig)
 * - 필드 마스크: id, 이름, 주소, 좌표, 유형 → "Text Search Pro" 요금 (평점·전화·영업시간은 Enterprise라 요청하지 않음)
 * - 받은 이름·주소·좌표는 점수 계산과 관리자 화면 표시에만 쓰고 저장하지 않음 (저장은 place_id만)
 * - Google types → 내부 카테고리 코드(CategoryHints): CE7 카페, FD6 음식점·술집, CT1 문화시설, AT4 관광명소, AD5 숙박
 * - 키가 없거나(설정 안 됨) 거부·할당량 초과면 SearchAuthException. 로그·예외에 키와 검색어를 넣지 않음
 */
public class GooglePlaceSearchClient implements PlaceSearchClient {

    static final String URL = "https://places.googleapis.com/v1/places:searchText";
    static final String FIELD_MASK =
            "places.id,places.displayName,places.formattedAddress,places.location,places.types,places.primaryType";

    private final RestClient restClient;
    private final String apiKey;
    private final int pageSize;

    public GooglePlaceSearchClient(RestClient restClient, String apiKey, int pageSize) {
        this.restClient = restClient;
        this.apiKey = apiKey == null ? "" : apiKey.strip();
        this.pageSize = Math.min(Math.max(pageSize, 1), 20);
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    @Override
    public List<PlaceCandidate> search(String query) {
        if (!isConfigured()) {
            throw new SearchAuthException("Google Places API 키가 설정되지 않았어요. (GOOGLE_PLACES_API_KEY)");
        }
        SearchResponse body;
        try {
            body = restClient.post()
                    .uri(URL)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Goog-Api-Key", apiKey)
                    .header("X-Goog-FieldMask", FIELD_MASK)
                    .body(Map.of("textQuery", query, "languageCode", "ko", "regionCode", "KR", "pageSize", pageSize))
                    .retrieve()
                    .body(SearchResponse.class);
        } catch (RestClientResponseException e) {
            int code = e.getStatusCode().value();
            if (code == 401 || code == 403) {
                throw new SearchAuthException("Google Places API가 요청을 거부했어요 (HTTP " + code + "). "
                        + "키의 API 제한(Places API (New))과 IP 제한, API 사용 설정을 확인하세요.");
            }
            if (code == 429) {
                throw new SearchAuthException("Google Places API 할당량을 넘었어요 (HTTP 429). 내일 다시 시도하거나 콘솔의 할당량을 확인하세요.");
            }
            throw e;
        }

        List<PlaceCandidate> out = new ArrayList<>();
        if (body == null || body.places() == null) {
            return out;
        }
        for (GooglePlace p : body.places()) {
            if (p.id() == null || p.location() == null) {
                continue;
            }
            out.add(new PlaceCandidate(
                    p.id(),
                    p.displayName() == null || p.displayName().text() == null ? "" : p.displayName().text(),
                    categoryCode(p.primaryType(), p.types()),
                    p.primaryType() == null ? "" : p.primaryType(),
                    p.formattedAddress() == null ? "" : p.formattedAddress(),
                    "",
                    p.location().latitude(),
                    p.location().longitude(),
                    "",
                    ""));
        }
        return out;
    }

    /** primaryType을 먼저 보고, 없거나 모르는 유형이면 types를 순서대로 봐요. 모두 모르면 빈 문자열. */
    static String categoryCode(String primaryType, List<String> types) {
        List<String> all = new ArrayList<>();
        if (primaryType != null) {
            all.add(primaryType);
        }
        if (types != null) {
            all.addAll(types);
        }
        for (String type : all) {
            String code = codeOf(type);
            if (!code.isEmpty()) {
                return code;
            }
        }
        return "";
    }

    private static String codeOf(String type) {
        if (type == null) {
            return "";
        }
        return switch (type) {
            case "cafe", "coffee_shop", "bakery", "dessert_shop", "tea_house", "cake_shop", "dessert_restaurant",
                 "ice_cream_shop", "juice_shop", "donut_shop", "confectionery", "chocolate_shop", "cat_cafe", "dog_cafe" -> "CE7";
            case "restaurant", "food", "meal_takeaway", "meal_delivery", "food_court", "diner",
                 "bar", "pub", "wine_bar", "cocktail_bar", "lounge_bar", "night_club", "bar_and_grill" -> "FD6";
            case "museum", "art_gallery", "performing_arts_theater", "movie_theater", "cultural_center",
                 "concert_hall", "auditorium", "library", "planetarium", "cultural_landmark" -> "CT1";
            case "tourist_attraction", "park", "amusement_park", "zoo", "aquarium", "national_park", "garden",
                 "botanical_garden", "historical_landmark", "historical_place", "monument", "observation_deck",
                 "market", "plaza", "hiking_area", "beach" -> "AT4";
            case "lodging", "hotel", "motel", "guest_house", "hostel", "bed_and_breakfast", "resort_hotel",
                 "inn", "extended_stay_hotel", "japanese_inn", "budget_japanese_inn", "farmstay", "cottage",
                 "private_guest_room", "campground" -> "AD5";
            default -> type.endsWith("_restaurant") ? "FD6" : "";
        };
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchResponse(List<GooglePlace> places) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GooglePlace(String id, LocalizedText displayName, String formattedAddress, LatLng location,
                       List<String> types, String primaryType) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LocalizedText(String text) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LatLng(double latitude, double longitude) {
    }
}
