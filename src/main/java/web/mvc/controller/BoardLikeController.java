package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.like.LikeResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.BoardLikeService;

// 공감 (U3-3, 로그인 필요). POST = 공감, DELETE = 취소. 여러 번 눌러도 결과는 같음
@RestController
@RequestMapping("/boards/{boardId}")
@RequiredArgsConstructor
public class BoardLikeController {

    private final BoardLikeService boardLikeService;

    @PostMapping("/likes")
    public ResponseEntity<LikeResDto> likeBoard(@PathVariable Long boardId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(boardLikeService.likeBoard(boardId, memberDetails.getMember().getMemberNo()));
    }

    @DeleteMapping("/likes")
    public ResponseEntity<LikeResDto> unlikeBoard(@PathVariable Long boardId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(boardLikeService.unlikeBoard(boardId, memberDetails.getMember().getMemberNo()));
    }

    @PostMapping("/comments/{commentId}/likes")
    public ResponseEntity<LikeResDto> likeComment(@PathVariable Long boardId, @PathVariable Long commentId,
                                                  @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(boardLikeService.likeComment(boardId, commentId, memberDetails.getMember().getMemberNo()));
    }

    @DeleteMapping("/comments/{commentId}/likes")
    public ResponseEntity<LikeResDto> unlikeComment(@PathVariable Long boardId, @PathVariable Long commentId,
                                                    @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(boardLikeService.unlikeComment(boardId, commentId, memberDetails.getMember().getMemberNo()));
    }
}
