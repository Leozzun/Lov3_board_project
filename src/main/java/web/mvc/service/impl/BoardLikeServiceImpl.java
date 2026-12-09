package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Board;
import web.mvc.domain.BoardComment;
import web.mvc.domain.Member;
import web.mvc.dto.like.LikeResDto;
import web.mvc.exception.BoardException;
import web.mvc.exception.MemberException;
import web.mvc.repository.BoardCommentLikeRepository;
import web.mvc.repository.BoardCommentRepository;
import web.mvc.repository.BoardLikeRepository;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.BoardViewRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.service.BoardLikeService;
import web.mvc.service.SchoolVerificationService;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 공감 (UNIV3 U3-3, SPEC 8-2)
 * - 글·댓글 둘 다, 한 사람 한 번(INSERT IGNORE + 유니크 키), 취소 가능, 내 글·댓글은 공감 불가
 * - 공감 수는 넣고 지운 줄 수만큼 쿼리로 바로 올리고 내림 (동시에 눌러도 맞게)
 * - 읽을 수 있는 글이어야 하고, 학교 인증 후, 학교 게시판은 같은 학교만 (댓글 쓰기와 같은 권한)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class BoardLikeServiceImpl implements BoardLikeService {

    private final BoardLikeRepository boardLikeRepository;
    private final BoardCommentLikeRepository boardCommentLikeRepository;
    private final BoardViewRepository boardViewRepository;
    private final BoardRepository boardRepository;
    private final BoardCommentRepository boardCommentRepository;
    private final MemberRepository memberRepository;
    private final BoardAccess boardAccess;
    private final SchoolVerificationService schoolVerificationService;
    private final Clock clock;

    @Override
    public LikeResDto likeBoard(Long boardId, Long memberNo) {
        Board board = likableBoard(boardId, memberNo);
        if (board.getMember().getMemberNo().equals(memberNo)) {
            throw new BoardException("내 글에는 공감할 수 없어요.");
        }
        if (boardLikeRepository.insertIgnore(boardId, memberNo, LocalDateTime.now(clock)) == 1) {
            boardRepository.addLikeCount(boardId, 1);
        }
        return new LikeResDto(true, boardRepository.likeCountOf(boardId));
    }

    @Override
    public LikeResDto unlikeBoard(Long boardId, Long memberNo) {
        likableBoard(boardId, memberNo);
        if (boardLikeRepository.deleteOne(boardId, memberNo) == 1) {
            boardRepository.addLikeCount(boardId, -1);
        }
        return new LikeResDto(false, boardRepository.likeCountOf(boardId));
    }

    @Override
    public LikeResDto likeComment(Long boardId, Long commentId, Long memberNo) {
        BoardComment comment = likableComment(boardId, commentId, memberNo);
        if (comment.getMember().getMemberNo().equals(memberNo)) {
            throw new BoardException("내 댓글에는 공감할 수 없어요.");
        }
        if (boardCommentLikeRepository.insertIgnore(commentId, memberNo, LocalDateTime.now(clock)) == 1) {
            boardCommentRepository.addLikeCount(commentId, 1);
        }
        return new LikeResDto(true, boardCommentRepository.likeCountOf(commentId));
    }

    @Override
    public LikeResDto unlikeComment(Long boardId, Long commentId, Long memberNo) {
        likableComment(boardId, commentId, memberNo);
        if (boardCommentLikeRepository.deleteOne(commentId, memberNo) == 1) {
            boardCommentRepository.addLikeCount(commentId, -1);
        }
        return new LikeResDto(false, boardCommentRepository.likeCountOf(commentId));
    }

    @Override
    public void onWithdraw(Long memberNo) {
        List<Long> boardIds = boardLikeRepository.findBoardIdsLikedBy(memberNo);
        List<Long> commentIds = boardCommentLikeRepository.findCommentIdsLikedBy(memberNo);
        boardLikeRepository.deleteByMemberNo(memberNo);
        boardCommentLikeRepository.deleteByMemberNo(memberNo);
        boardViewRepository.deleteByMemberNo(memberNo);
        if (!boardIds.isEmpty()) boardRepository.recountLikes(boardIds);
        if (!commentIds.isEmpty()) boardCommentRepository.recountLikes(commentIds);
    }

    private Board likableBoard(Long boardId, Long memberNo) {
        Member member = memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원 번호 없음"));
        schoolVerificationService.requireSchoolVerified(member);     // 공감도 학교 인증 후 (관리자 예외)
        Board board = boardAccess.readable(boardId, member, false);
        boardAccess.requireWritable(board, member);
        return board;
    }

    private BoardComment likableComment(Long boardId, Long commentId, Long memberNo) {
        likableBoard(boardId, memberNo);
        return boardCommentRepository.findById(commentId)
                .filter(c -> c.getBoard().getBoardId().equals(boardId))
                .filter(c -> BoardComment.STATUS_ACTIVE.equals(c.getStatus()))
                .orElseThrow(() -> new BoardException("댓글이 없어요.", HttpStatus.NOT_FOUND));
    }
}
