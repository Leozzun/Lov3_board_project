package web.mvc.dto.place;

import lombok.Getter;
import web.mvc.domain.Place;
import web.mvc.place.google.GoogleMapsLinks;

// 장소 응답 DTO (DB에 저장된 값만. Google 주소는 /places/{id}/google로 따로)
@Getter
public class PlaceResDto {

    private Long placeId;
    private String placeName;
    private String placeImg;           // 화면 표시용 서명 URL (1시간 유효)
    private String placeImgKey;        // 수정 폼용 S3 키 (수정 저장 시 이 값을 그대로 보냄)
    private String placeInfo;
    private Long regionId;             // 지역 (없으면 null: 예전 수동 장소)
    private String regionName;         // "서울 성동구"
    private String placeCategory;      // CAFE/FOOD/BAR/CULTURE/ATTRACTION/ETC (없으면 null)
    private boolean google;            // AI로 확정한 Google 장소인지
    private String googlePlaceId;      // Google 장소면 place_id (상세의 지도 Embed용, 공개 값), 아니면 null
    private String mapsUrl;            // Google 장소면 place_id 지도 링크 (요금 없음), 아니면 null

    public PlaceResDto(Place place, String placeImgUrl) {
        this.placeId = place.getPlaceId();
        this.placeName = place.getPlaceName();
        this.placeImg = placeImgUrl;
        this.placeImgKey = place.getPlaceImg();
        this.placeInfo = place.getPlaceInfo();
        if (place.getRegion() != null) {
            this.regionId = place.getRegion().getRegionId();
            this.regionName = place.getRegion().getDisplayName();
        }
        this.placeCategory = place.getPlaceCategory();
        this.google = place.getGooglePlaceId() != null;
        this.googlePlaceId = place.getGooglePlaceId();
        this.mapsUrl = google ? GoogleMapsLinks.place(place.getPlaceName(), place.getGooglePlaceId()) : null;
    }
}
