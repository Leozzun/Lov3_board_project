package web.mvc.dto.school;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 학과 추가(name 필수) / 수정(보낸 값만 바꿈: name, hidden)
@Getter @Setter @NoArgsConstructor
public class SchoolDepartmentReqDto {

    private String departmentName;     // 1~50자
    private Boolean hidden;            // true = 목록에서 뺌
}
