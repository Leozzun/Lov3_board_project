package web.mvc.dto.place;

import lombok.Getter;

// 확정 결과: 새로 만들었는지(created) 이미 있던 장소를 재사용했는지
@Getter
public class PlaceConfirmResDto {

    private final Long placeId;
    private final String placeName;
    private final String googlePlaceId;
    private final boolean created;

    public PlaceConfirmResDto(Long placeId, String placeName, String googlePlaceId, boolean created) {
        this.placeId = placeId;
        this.placeName = placeName;
        this.googlePlaceId = googlePlaceId;
        this.created = created;
    }
}
