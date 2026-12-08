package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.comment.CommentReqDto;
import web.mvc.dto.comment.CommentResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.BoardCommentService;

import java.util.List;

// 댓글·답글 (U3-2, 로그인 필요). 수정 없음
@RestController
@RequestMapping("/boards/{boardId}/comments")
@RequiredArgsConstructor
public class BoardCommentController {

    private final BoardCommentService boardCommentService;

    @GetMapping
    public ResponseEntity<List<CommentResDto>> getComments(@PathVariable Long boardId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(boardCommentService.getComments(boardId, memberDetails.getMember().getMemberNo()));
    }

    @PostMapping
    public ResponseEntity<CommentResDto> addComment(@PathVariable Long boardId, @RequestBody CommentReqDto dto,
                                                    @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.status(HttpStatus.CREATED).body(boardCommentService.addComment(boardId, dto, memberDetails.getMember().getMemberNo()));
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(@PathVariable Long boardId, @PathVariable Long commentId,
                                              @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        boardCommentService.deleteComment(boardId, commentId, memberDetails.getMember().getMemberNo());
        return ResponseEntity.noContent().build();
    }
}
