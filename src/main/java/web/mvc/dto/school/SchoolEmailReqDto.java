package web.mvc.dto.school;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 학교 인증 요청: 코드 받기는 schoolEmail만, 확인은 schoolEmail + code
@Getter @Setter @NoArgsConstructor
public class SchoolEmailReqDto {

    private String schoolEmail;
    private String code;
}
