package web.mvc.dto.place;

import lombok.Getter;

// Google 후보 장소 (관리자 화면 표시용. 이름·주소는 Google 데이터라 저장하지 않음, 화면에 "Google 제공" 표시)
@Getter
public class GoogleCandidateResDto {

    private final String googlePlaceId;
    private final String name;
    private final String address;
    private final boolean lodging;            // 숙박 유형 → 화면 경고
    private final Double score;               // 장소 추출 점수 (0~1). 직접 검색은 null
    private final String mapsUrl;             // Google 지도에서 확인 (place_id 링크, 요금 없음)
    private final Long registeredPlaceId;     // 이미 등록된 장소면 그 place_id (확정하면 재사용)
    private final Long suggestedRegionId;     // 주소의 시/구로 찾은 지역 (없으면 null)
    private final String suggestedCategory;   // CAFE/FOOD/BAR/CULTURE/ATTRACTION/ETC

    public GoogleCandidateResDto(String googlePlaceId, String name, String address, boolean lodging, Double score, String mapsUrl,
                                 Long registeredPlaceId, Long suggestedRegionId, String suggestedCategory) {
        this.googlePlaceId = googlePlaceId;
        this.name = name;
        this.address = address;
        this.lodging = lodging;
        this.score = score;
        this.mapsUrl = mapsUrl;
        this.registeredPlaceId = registeredPlaceId;
        this.suggestedRegionId = suggestedRegionId;
        this.suggestedCategory = suggestedCategory;
    }
}
