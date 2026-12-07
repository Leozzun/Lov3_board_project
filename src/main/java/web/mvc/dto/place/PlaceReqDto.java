package web.mvc.dto.place;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 장소 등록 / 수정 요청 DTO (관리자 전용). 수정은 전체 교체 (지역·카테고리 null = 지정 안 함)
@Getter @Setter @NoArgsConstructor
public class PlaceReqDto {

    private String placeName;
    private String placeImg;
    private String placeInfo;
    private Long regionId;
    private String placeCategory;
}
