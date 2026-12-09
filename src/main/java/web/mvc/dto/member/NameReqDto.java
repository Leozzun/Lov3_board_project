package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 온보딩 닉네임 입력 (한 번만, 2~10자. 이후 수정은 PUT /members/my)
@Getter @Setter @NoArgsConstructor
public class NameReqDto {

    private String name;
}
