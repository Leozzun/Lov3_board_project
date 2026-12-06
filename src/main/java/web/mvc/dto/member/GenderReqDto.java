package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 온보딩 성별 입력 (한 번만, MALE / FEMALE)
@Getter @Setter @NoArgsConstructor
public class GenderReqDto {

    private String gender;
}
