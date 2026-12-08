package web.mvc.service;

import web.mvc.dto.comment.CommentReqDto;
import web.mvc.dto.comment.CommentResDto;

import java.util.List;

public interface BoardCommentService {

    // 최상위 댓글 목록 (각각 답글 포함, 오래된 순)
    List<CommentResDto> getComments(Long boardId, Long viewerNo);

    CommentResDto addComment(Long boardId, CommentReqDto dto, Long memberNo);

    void deleteComment(Long boardId, Long commentId, Long memberNo);

    // 삭제한 지 30일 지난 댓글 정리 → 처리한 수
    int purgeDeleted();

    // 탈퇴: 그 회원의 댓글 삭제 (다른 사람 답글이 달린 댓글은 "삭제된 댓글" 자리만)
    void onWithdraw(Long memberNo);
}
