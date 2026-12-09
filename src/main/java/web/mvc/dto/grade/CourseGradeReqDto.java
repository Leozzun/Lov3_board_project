package web.mvc.dto.grade;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 과목 성적 넣기 (U4-3). grade null = 수강 중, excludeFromGpa = 계산에서 빼기 (재수강으로 대체된 과목 등)
@Getter @Setter @NoArgsConstructor
public class CourseGradeReqDto {

    private String grade;
    private Boolean excludeFromGpa;
}
