package web.mvc.place.google;

// Google Places 하루 호출 제한 키 (ai_daily_usage.feature에 이 이름으로 셈, AI 전체 한도와 별개)
public enum GoogleApi {
    GOOGLE_TEXT_SEARCH,     // Text Search (검색어 1개 = 1회). 장소 추출·관리자 직접 검색
    GOOGLE_DETAILS          // Place Details (장소 1개 = 1회). 장소 탭 상세 (7-4)
}
