package web.mvc.dto.meeting;

// 대표의 카페 고르기 (추천 3곳 또는 카페 검색 결과의 place_id)
public record CafeChoiceReqDto(String placeId) {
}
