package web.mvc.dto.school;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 학과 추가(name 필수) / 수정(보낸 값만 바꿈: name, hidden)
@Getter @Setter @NoArgsConstructor
public class SchoolDepartmentReqDto {

    private String departmentName;     // 1~50자
    private Boolean hidden;            // true = 목록에서 뺌

    // 합치기(POST …/{학과}/merge): 직접 입력된 학과 이름 하나 또는 목록의 다른 학과 번호 하나
    private String mergeName;
    private Long mergeDepartmentId;
}
