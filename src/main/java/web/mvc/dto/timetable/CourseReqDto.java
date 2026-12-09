package web.mvc.dto.timetable;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

// 과목 추가·수정 요청 (U4-1). 수정 때 시간대는 보낸 목록으로 통째로 바뀜
@Getter @Setter @NoArgsConstructor
public class CourseReqDto {

    private String name;                 // 1~50자
    private String professor;            // 선택, 30자
    private String room;                 // 선택, 30자
    private BigDecimal credit;           // 0~10, 0.5 단위 (없으면 3)
    private Boolean major;               // 전공 여부 (없으면 아니오)
    private Integer colorIndex;          // 0~9 (없으면 추가 때 자동, 수정 때 그대로)
    private List<CourseTimeDto> times;   // 최대 7개, 없어도 됨
}
