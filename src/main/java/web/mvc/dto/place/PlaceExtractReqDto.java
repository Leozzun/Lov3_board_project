package web.mvc.dto.place;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 AI 장소 추출 요청 (인스타 캡션, 블로그 글, 메모. 최대 6000자)
@Getter @Setter @NoArgsConstructor
public class PlaceExtractReqDto {

    private String text;
}
