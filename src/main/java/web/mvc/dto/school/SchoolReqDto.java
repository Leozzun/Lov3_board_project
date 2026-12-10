package web.mvc.dto.school;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 학교 추가(이름·지역 필수) / 수정(보낸 항목만, null = 그대로)
@Getter @Setter @NoArgsConstructor
public class SchoolReqDto {

    private String schoolName;     // 2~50자
    private Long regionId;
    private Boolean active;        // false = 사용 안 함 (지우지 않음)
    private Boolean meetingEnabled; // true = 매주 과팅 초안 생성 (U5-1)
    private String googlePlaceId;   // 학교 위치 (U5-3, 추천 카페 기준). 빈 글자 = 지움
}
