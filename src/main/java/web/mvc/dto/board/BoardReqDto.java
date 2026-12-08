package web.mvc.dto.board;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 게시글 등록 / 수정 요청 DTO
@Getter @Setter @NoArgsConstructor
public class BoardReqDto {

    private String title;
    private String content;
}
