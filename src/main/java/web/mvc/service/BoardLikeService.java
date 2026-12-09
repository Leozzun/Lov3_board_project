package web.mvc.service;

import web.mvc.dto.like.LikeResDto;

public interface BoardLikeService {

    // 글·댓글 공감 / 취소 (한 사람 한 번, 내 글·댓글은 안 됨, 학교 인증 후)
    LikeResDto likeBoard(Long boardId, Long memberNo);

    LikeResDto unlikeBoard(Long boardId, Long memberNo);

    LikeResDto likeComment(Long boardId, Long commentId, Long memberNo);

    LikeResDto unlikeComment(Long boardId, Long commentId, Long memberNo);

    // 탈퇴: 그 회원의 공감·조회 기록 삭제, 공감 수 다시 계산
    void onWithdraw(Long memberNo);
}
