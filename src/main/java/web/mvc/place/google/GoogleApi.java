package web.mvc.place.google;

// Google Places 하루 호출 제한 키 (ai_daily_usage.feature에 이 이름으로 셈, AI 전체 한도와 별개)
public enum GoogleApi {
    GOOGLE_TEXT_SEARCH,     // Text Search (검색어 1개 = 1회). 장소 추출·관리자 직접 검색
    GOOGLE_DETAILS,         // Place Details (장소 1개 = 1회). 장소 탭 상세 (7-4), 미팅 카페 카드·학교 위치 (U5-3)
    GOOGLE_NEARBY,          // Nearby Search (1회). 미팅 추천 카페 (U5-3)
    GOOGLE_PHOTO,           // Place Photos (사진 1장 = 1회). 미팅 카페 사진 (U5-3, SPEC 19)
    GOOGLE_CAFE_SEARCH      // 회원별 하루 카페 검색 횟수 (member_daily_usage에만, 전체는 GOOGLE_TEXT_SEARCH로 셈)
}
