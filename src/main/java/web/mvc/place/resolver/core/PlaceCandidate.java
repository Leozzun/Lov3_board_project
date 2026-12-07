package web.mvc.place.resolver.core;

/**
 * 장소 검색 API가 돌려준 후보 장소. 검색 제공자와 무관한 공통 형태.
 * Google 후보의 이름·주소·좌표는 화면 표시와 점수 계산에만 쓰고 저장하지 않음 (저장은 id = Google place_id만)
 */
public record PlaceCandidate(
        String id,
        String name,
        String categoryGroupCode,
        String categoryName,
        String address,
        String roadAddress,
        double lat,
        double lng,
        String url,
        String phone) {
}
