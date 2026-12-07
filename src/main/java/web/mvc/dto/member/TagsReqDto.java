package web.mvc.dto.member;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// 내 취향 태그 저장 요청 (최대 5개, 보낸 목록으로 교체)
@Getter @Setter @NoArgsConstructor
public class TagsReqDto {

    private List<Long> tagIds;
}
