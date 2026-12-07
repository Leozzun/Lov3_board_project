package web.mvc.dto.tag;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// 관리자 태그 순서 변경 요청: 전체 태그 번호를 원하는 순서대로 (숨긴 태그 포함)
@Getter @Setter @NoArgsConstructor
public class TagOrderReqDto {

    private List<Long> tagIds;
}
