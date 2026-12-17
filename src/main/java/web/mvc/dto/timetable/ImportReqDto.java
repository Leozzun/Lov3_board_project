package web.mvc.dto.timetable;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 우리 과 시간표 가져오기. mode: MERGE(합치기) / REPLACE(덮어쓰기)
// REPLACE는 미리보기에서 본 "지워질 과목 수·성적 수"를 같이 보냄 → 그 사이 바뀌었으면 409 (모르는 성적이 지워지지 않게)
@Getter @Setter @NoArgsConstructor
public class ImportReqDto {

    private String mode;
    private Integer expectedCourses;
    private Integer expectedGrades;
}
