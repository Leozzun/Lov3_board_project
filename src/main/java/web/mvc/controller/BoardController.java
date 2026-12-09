package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.board.BoardReqDto;
import web.mvc.dto.board.BoardResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.BoardService;

import java.util.List;

// 게시판 (로그인 필요, SecurityConfig). scope: SCHOOL(우리 학교) / ALL(전체, 기본), boardType: FREE(기본) / SECRET / INFO / MEETING_REVIEW
@RestController
@RequestMapping("/boards")
@RequiredArgsConstructor
public class BoardController {

    private final BoardService boardService;

    // schoolId: 관리자가 학교 게시판을 볼 때만 (회원은 내 학교로 고정)
    @GetMapping
    public ResponseEntity<Page<BoardResDto>> getBoards(
            @RequestParam(defaultValue = "ALL") String scope,
            @RequestParam(defaultValue = "FREE") String boardType,
            @RequestParam(required = false) Long schoolId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(boardService.getBoards(scope, boardType, schoolId, page, size, memberDetails.getMember().getMemberNo()));
    }

    // 인기글 (홈): scope=ALL(전체 자유) / SCHOOL(내 학교 모든 게시판). 최근 7일, 점수 높은 순 최대 3개
    @GetMapping("/popular")
    public ResponseEntity<List<BoardResDto>> getPopular(@RequestParam(defaultValue = "ALL") String scope,
                                                        @RequestParam(required = false) Long schoolId,
                                                        @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(boardService.getPopular(scope, schoolId, memberDetails.getMember().getMemberNo()));
    }

    @GetMapping("/{boardId}")
    public ResponseEntity<BoardResDto> getBoard(@PathVariable Long boardId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {

        BoardResDto result = boardService.getBoard(boardId, memberDetails.getMember().getMemberNo());

        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    @GetMapping("/my")
    public ResponseEntity<List<BoardResDto>> getMyBoards(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(boardService.getMyBoards(memberDetails.getMember().getMemberNo()));
    }

    @GetMapping("/search")
    public ResponseEntity<List<BoardResDto>> searchBoards(@RequestParam String keyword,
                                                          @RequestParam(defaultValue = "ALL") String scope,
                                                          @RequestParam(defaultValue = "FREE") String boardType,
                                                          @RequestParam(required = false) Long schoolId,
                                                          @AuthenticationPrincipal CustomMemberDetails memberDetails) {

        List<BoardResDto> result = boardService.searchBoards(keyword, scope, boardType, schoolId, memberDetails.getMember().getMemberNo());

        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    @PostMapping
    public ResponseEntity<BoardResDto> addBoard(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody BoardReqDto boardReqDto) {

        BoardResDto result = boardService.addBoard(boardReqDto, memberDetails.getMember().getMemberNo());

        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PutMapping("/{boardId}")
    public ResponseEntity<BoardResDto> updateBoard(@PathVariable Long boardId, @RequestBody BoardReqDto boardReqDto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {

        BoardResDto result = boardService.updateBoard(boardId, boardReqDto, memberDetails.getMember().getMemberNo());

        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    @DeleteMapping("/{boardId}")
    public ResponseEntity<Void> deleteBoard(@PathVariable Long boardId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {

        boardService.deleteBoard(boardId, memberDetails.getMember().getMemberNo(), memberDetails.getMember().getRole());

        return ResponseEntity.noContent().build();
    }
}
