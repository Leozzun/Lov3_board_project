package web.mvc.dto.tag;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 관리자 태그 추가·수정 요청 — 수정은 보낸 항목만 (null = 그대로)
@Getter @Setter @NoArgsConstructor
public class TagReqDto {

    private String name;        // 1~10자, 중복 불가
    private Boolean active;     // false = 숨김, true = 다시 보이기
}
