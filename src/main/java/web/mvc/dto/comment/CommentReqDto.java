package web.mvc.dto.comment;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 댓글·답글 작성 (수정은 없음, 삭제만)
@Getter @Setter @NoArgsConstructor
public class CommentReqDto {

    private String content;              // 1~1000자
    private Boolean anonymous;           // 비밀 게시판은 항상 익명
    private Long parentCommentId;        // 답글이면 원 댓글 (답글에 답하면 같은 댓글 아래로)
}
