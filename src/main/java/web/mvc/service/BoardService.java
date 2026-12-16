package web.mvc.service;

import org.springframework.data.domain.Page;
import web.mvc.dto.board.BoardReqDto;
import web.mvc.dto.board.BoardResDto;
import web.mvc.dto.home.BoardPreviewResDto;

import java.time.LocalDateTime;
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

    // 홈 우리 학교 게시판 미리보기 (U6): 종류(자유·비밀·정보·과팅 후기) 순서대로 최신 글 1개 + since 이후 새 글 수. 학교 없는 회원(관리자)은 빈 목록
    List<BoardPreviewResDto> getSchoolPreview(Long viewerNo, LocalDateTime since);

    // 관리자 홈에서 고른 학교의 미리보기 (2026-12-16). 학교 확인(있음·사용 중)은 부르는 쪽(HomeService)에서
    List<BoardPreviewResDto> getSchoolPreviewBySchool(Long schoolId, LocalDateTime since);

    // 삭제한 지 30일 지난 글 완전 삭제 → 지운 수
    int purgeDeleted();

    // 조회수 중복 확인 기록 중 오늘 이전 것 삭제 → 지운 수
    int purgeOldViews();
}
