package web.mvc.dto.meeting;

// 카페·학교 검색 결과 한 줄 (U5-3). 고르면 placeId만 저장
public record CafeHitResDto(String placeId, String name, String address) {
}
