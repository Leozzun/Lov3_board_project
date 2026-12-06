package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 본인 탈퇴 요청 (비밀번호 재확인)
@Getter @Setter @NoArgsConstructor
public class WithdrawReqDto {

    private String pwd;
}
