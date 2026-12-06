package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

// 기존 회원 생년월일 입력 (한 번만)
@Getter @Setter @NoArgsConstructor
public class BirthDateReqDto {

    private LocalDate birthDate;    // yyyy-MM-dd
}
