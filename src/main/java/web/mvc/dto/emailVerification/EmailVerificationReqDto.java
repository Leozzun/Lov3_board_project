package web.mvc.dto.emailVerification;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 이메일 인증 요청 DTO (발송: email만, 확인: email + code)
@Getter @Setter @NoArgsConstructor
public class EmailVerificationReqDto {

    private String email;
    private String code;
}
