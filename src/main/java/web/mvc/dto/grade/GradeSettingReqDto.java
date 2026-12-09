package web.mvc.dto.grade;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

// 학점 계산기 설정 (U4-3). graduationCredit null = 목표 없음
@Getter @Setter @NoArgsConstructor
public class GradeSettingReqDto {

    private BigDecimal gradeScale;        // 4.5 / 4.3
    private Integer graduationCredit;     // 1~300
}
