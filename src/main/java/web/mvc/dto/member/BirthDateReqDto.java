package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

// 미팅 첫 신청 때 생년월일 입력 (한 번만, 이후 수정은 관리자만, U5-2)
@Getter @Setter @NoArgsConstructor
public class BirthDateReqDto {

    private LocalDate birthDate;
}
