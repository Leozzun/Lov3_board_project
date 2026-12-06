package web.mvc.dto.place;

import lombok.Getter;
import web.mvc.domain.Place;

// 장소 응답 DTO
@Getter
public class PlaceResDto {

    private Long placeId;
    private String placeName;
    private String placeImg;           // 화면 표시용 서명 URL (1시간 유효)
    private String placeImgKey;        // 수정 폼용 S3 키 (수정 저장 시 이 값을 그대로 보냄)
    private String placeInfo;

    public PlaceResDto(Place place, String placeImgUrl) {
        this.placeId = place.getPlaceId();
        this.placeName = place.getPlaceName();
        this.placeImg = placeImgUrl;
        this.placeImgKey = place.getPlaceImg();
        this.placeInfo = place.getPlaceInfo();
    }
}
