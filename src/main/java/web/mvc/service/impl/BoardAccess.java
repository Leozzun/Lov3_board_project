package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import web.mvc.domain.Board;
import web.mvc.domain.Member;
import web.mvc.domain.School;
import web.mvc.exception.BoardException;
import web.mvc.repository.BoardRepository;

// 게시글 읽기·쓰기 권한 (글·댓글 서비스 공용, U3)
@Component
@RequiredArgsConstructor
class BoardAccess {

    private final BoardRepository boardRepository;

    // 읽을 수 있는 글: 보이는 상태, 정지 회원 글 아님(관리자 제외), 학교 게시판이면 같은 학교·작성자 본인·관리자
    // forUpdate: 댓글을 달 때 글 행을 잠금 (댓글 수·익명 번호를 동시에 올리지 않게)
    Board readable(Long boardId, Member viewer, boolean forUpdate) {
        boolean admin = isAdmin(viewer);
        Board board = (forUpdate ? boardRepository.findByIdForUpdate(boardId) : boardRepository.findById(boardId))
                .filter(b -> Board.STATUS_ACTIVE.equals(b.getStatus()) || (admin && Board.STATUS_HIDDEN.equals(b.getStatus())))
                .filter(b -> admin || !Member.STATUS_SUSPENDED.equals(b.getMember().getStatus()))
                .orElseThrow(() -> new BoardException("글번호 없음", HttpStatus.NOT_FOUND));    // 없는 글·숨긴 글은 똑같이 404
        boolean mine = board.getMember().getMemberNo().equals(viewer.getMemberNo());
        if (board.getSchool() != null && !admin && !mine && !sameSchool(board.getSchool(), viewer.getSchool())) {
            throw new BoardException("같은 학교 회원만 볼 수 있어요.", HttpStatus.FORBIDDEN);
        }
        return board;
    }

    // 학교 게시판 글에 댓글을 달 수 있는지: 같은 학교 (관리자 예외). 학교를 바꾼 작성자도 이전 학교 글에는 못 닮
    void requireWritable(Board board, Member viewer) {
        if (board.getSchool() != null && !isAdmin(viewer) && !sameSchool(board.getSchool(), viewer.getSchool())) {
            throw new BoardException("같은 학교 회원만 댓글을 달 수 있어요.", HttpStatus.FORBIDDEN);
        }
    }

    static boolean sameSchool(School a, School b) {
        return a != null && b != null && a.getSchoolId().equals(b.getSchoolId());
    }

    static boolean isAdmin(Member member) {
        return "ROLE_ADMIN".equals(member.getRole());
    }
}
