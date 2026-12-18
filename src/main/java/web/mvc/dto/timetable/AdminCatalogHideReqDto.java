package web.mvc.dto.timetable;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 숨김 (U4-6 5단계). kind BUNDLE은 department가 필요, COURSE는 학교 전체라 department를 안 봄. key는 목록 응답의 key
@Getter @Setter @NoArgsConstructor
public class AdminCatalogHideReqDto {

    private Long schoolId;
    private Integer year;
    private String term;
    private String department;
    private String kind;
    private String key;
}
