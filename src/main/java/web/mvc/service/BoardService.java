package web.mvc.service;

import org.springframework.data.domain.Page;
import web.mvc.dto.board.BoardReqDto;
import web.mvc.dto.board.BoardResDto;

import java.util.List;

public interface BoardService {

    // scope: SCHOOL / ALL, boardType: FREE / SECRET / INFO / MEETING_REVIEW, schoolId: 관리자가 학교 게시판을 볼 때만
    Page<BoardResDto> getBoards(String scope, String boardType, Long schoolId, int page, int size, Long viewerNo);

    BoardResDto getBoard(Long boardId, Long viewerNo);

    List<BoardResDto> getMyBoards(Long memberNo);

    List<BoardResDto> searchBoards(String keyword, String scope, String boardType, Long schoolId, Long viewerNo);

    BoardResDto addBoard(BoardReqDto boardReqDto, Long memberNo);

    BoardResDto updateBoard(Long boardId, BoardReqDto boardReqDto, Long memberNo);

    void deleteBoard(Long boardId, Long memberNo, String role);

    // 삭제한 지 30일 지난 글 완전 삭제 → 지운 수
    int purgeDeleted();
}
