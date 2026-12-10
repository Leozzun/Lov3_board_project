package web.mvc.service;

import org.springframework.data.domain.Page;
import web.mvc.dto.board.BoardReqDto;
import web.mvc.dto.board.BoardResDto;

import java.util.Collection;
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

    // 인기글 (U3-3): 최근 N일 글 중 점수(공감·댓글·조회 가중치) 높은 순 최대 N개. scope: SCHOOL(내 학교, 관리자는 schoolId) / ALL(전체 자유)
    List<BoardResDto> getPopular(String scope, Long schoolId, Long viewerNo);

    // 우리 학교 최신글 (홈, U6): 모든 종류 섞어서 최신순 size개, excludeIds(인기글)는 빼고 채움. 학교 없는 회원(관리자)은 빈 목록
    List<BoardResDto> getSchoolLatest(Long viewerNo, Collection<Long> excludeIds, int size);

    // 삭제한 지 30일 지난 글 완전 삭제 → 지운 수
    int purgeDeleted();

    // 조회수 중복 확인 기록 중 오늘 이전 것 삭제 → 지운 수
    int purgeOldViews();
}
