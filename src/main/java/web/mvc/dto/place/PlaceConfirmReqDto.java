package web.mvc.dto.place;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// 관리자 장소 확정 요청 (여러 곳 한 번에. 하나라도 잘못되면 전부 저장 안 함)
@Getter @Setter @NoArgsConstructor
public class PlaceConfirmReqDto {

    private List<Item> places;

    @Getter @Setter @NoArgsConstructor
    public static class Item {
        private String googlePlaceId;
        private String placeName;           // 관리자가 확인한 이름 (Google 이름을 그대로 저장하지 않음). 1~100자
        private Long regionId;
        private String placeCategory;       // CAFE/FOOD/BAR/CULTURE/ATTRACTION/ETC
        private String placeInfo;           // 설명 (선택, 관리자 작성, 500자까지)
        private Boolean publicConfirmed;    // "공개 장소 확인" (숙박업소·개인 공간 아님). true가 아니면 거부
    }
}
