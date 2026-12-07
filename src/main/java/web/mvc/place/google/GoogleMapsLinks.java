package web.mvc.place.google;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Google 지도 링크 (공식 Maps URLs 형식, Places API 호출·요금 없음)
 * https://www.google.com/maps/search/?api=1&query=<이름>&query_place_id=<place_id>
 * - query는 필수, place_id로 찾지 못할 때만 query로 검색 (developers.google.com/maps/documentation/urls)
 * - 이름은 관리자가 확인한 이름(place_name) 또는 화면에 잠깐 보여주는 후보 이름
 */
public final class GoogleMapsLinks {

    private GoogleMapsLinks() {
    }

    public static String place(String name, String googlePlaceId) {
        return "https://www.google.com/maps/search/?api=1&query=" + encode(name == null || name.isBlank() ? "place" : name)
                + "&query_place_id=" + encode(googlePlaceId);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
