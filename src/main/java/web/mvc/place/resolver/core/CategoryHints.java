package web.mvc.place.resolver.core;

import java.util.Locale;
import java.util.Map;

/**
 * AI가 준 카테고리 힌트("카페", "식당" ...)를 후보의 카테고리 코드 점수로 바꿔요.
 * 값은 "이 코드면 힌트와 얼마나 잘 맞는가"(1.0 = 딱 맞음, 0.5 = 애매하게 맞음).
 * 코드: CE7 카페, FD6 음식점(술집 포함), CT1 문화시설, AT4 관광명소, AD5 숙박
 * (lab의 카카오 코드를 그대로 내부 코드로 씀. Google types는 GooglePlaceSearchClient에서 이 코드로 바꿈)
 */
public final class CategoryHints {

    private CategoryHints() {
    }

    /** 힌트를 모르거나 비어 있으면 빈 Map (= 카테고리 점수를 쓰지 않음). */
    public static Map<String, Double> creditsFor(String hint) {
        if (hint == null || hint.isBlank()) {
            return Map.of();
        }
        String h = hint.toLowerCase(Locale.ROOT);
        if (containsAny(h, "술집", "펍", "이자카야", "와인", "맥주", "칵테일", "포차", "bar")) {
            return Map.of("FD6", 1.0, "CE7", 0.3);
        }
        if (containsAny(h, "카페", "커피", "디저트", "베이커리", "빵", "케이크", "티룸")) {
            return Map.of("CE7", 1.0, "FD6", 0.5);
        }
        if (containsAny(h, "식당", "맛집", "음식", "레스토랑", "브런치", "밥집", "고기", "국수", "라멘")) {
            return Map.of("FD6", 1.0, "CE7", 0.4);
        }
        if (containsAny(h, "전시", "미술관", "박물관", "갤러리", "공연", "영화", "극장", "팝업")) {
            return Map.of("CT1", 1.0, "AT4", 0.5);
        }
        if (containsAny(h, "관광", "공원", "산책", "전망", "명소", "시장", "거리", "궁")) {
            return Map.of("AT4", 1.0, "CT1", 0.5);
        }
        if (containsAny(h, "숙소", "호텔", "펜션", "스테이", "숙박")) {
            return Map.of("AD5", 1.0);
        }
        return Map.of();
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String k : keywords) {
            if (text.contains(k)) {
                return true;
            }
        }
        return false;
    }
}
