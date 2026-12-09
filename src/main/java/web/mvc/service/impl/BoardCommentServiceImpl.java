package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Board;
import web.mvc.domain.BoardAnonymous;
import web.mvc.domain.BoardComment;
import web.mvc.domain.Member;
import web.mvc.dto.comment.CommentReqDto;
import web.mvc.dto.comment.CommentResDto;
import web.mvc.exception.BoardException;
import web.mvc.exception.MemberException;
import web.mvc.repository.BoardAnonymousRepository;
import web.mvc.repository.BoardCommentLikeRepository;
import web.mvc.repository.BoardCommentRepository;
import web.mvc.repository.BoardRepository;
import web.mvc.repository.MemberRepository;
import web.mvc.service.BoardCommentService;
import web.mvc.service.SchoolVerificationService;
import web.mvc.text.ContactPatternChecker;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 댓글·답글 (UNIV3 U3-2, SPEC 8-2)
 * - 읽기·쓰기 권한은 글과 같음 (BoardAccess). 쓰기는 학교 인증 후, 학교 게시판은 같은 학교만
 * - 답글은 1단계: 답글에 답하면 원 댓글 아래로
 * - 익명: 같은 글 안에서 회원마다 "익명N" 고정(board_anonymous), 글쓴이는 "글쓴이". 비밀 게시판은 항상 익명
 * - 수정 없음, 삭제만. 삭제·숨김 댓글은 답글이 있으면 "삭제된 댓글" 자리로 남고 없으면 안 보임
 * - 삭제는 30일 보관 뒤 정리(답글이 남아 있으면 내용만 비움). 탈퇴는 바로
 */
@Service
@RequiredArgsConstructor
@Transactional
public class BoardCommentServiceImpl implements BoardCommentService {

    private static final int CONTENT_MAX = 1000;
    static final String WRITER_LABEL = "글쓴이";

    private final BoardCommentRepository boardCommentRepository;
    private final BoardAnonymousRepository boardAnonymousRepository;
    private final BoardCommentLikeRepository boardCommentLikeRepository;
    private final BoardRepository boardRepository;
    private final MemberRepository memberRepository;
    private final BoardAccess boardAccess;
    private final SchoolVerificationService schoolVerificationService;
    private final ContactPatternChecker contactPatternChecker;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<CommentResDto> getComments(Long boardId, Long viewerNo) {
        Member viewer = member(viewerNo);
        Board board = boardAccess.readable(boardId, viewer, false);
        boolean admin = BoardAccess.isAdmin(viewer);
        Map<Long, Integer> anonymousNos = boardAnonymousRepository.findByBoardId(boardId).stream()
                .collect(Collectors.toMap(BoardAnonymous::getMemberNo, BoardAnonymous::getAnonymousNo));

        Set<Long> liked = new HashSet<>(boardCommentLikeRepository.findLikedCommentIds(boardId, viewerNo));
        List<BoardComment> all = boardCommentRepository.findAllOfBoard(boardId);
        Map<Long, List<BoardComment>> replies = all.stream().filter(c -> c.getParentBoardCommentId() != null)
                .collect(Collectors.groupingBy(BoardComment::getParentBoardCommentId, LinkedHashMap::new, Collectors.toList()));

        List<CommentResDto> result = new ArrayList<>();
        for (BoardComment top : all) {
            if (top.getParentBoardCommentId() != null) continue;
            List<CommentResDto> visibleReplies = replies.getOrDefault(top.getBoardCommentId(), List.of()).stream()
                    .filter(r -> visible(r, admin))
                    .map(r -> toResDto(r, board, anonymousNos, viewerNo, liked)).toList();
            CommentResDto dto;
            if (visible(top, admin)) {
                dto = toResDto(top, board, anonymousNos, viewerNo, liked);
            } else if (!visibleReplies.isEmpty()) {
                dto = CommentResDto.placeholder(top);          // 지워진 댓글이지만 답글이 남아 있음
            } else {
                continue;
            }
            dto.getReplies().addAll(visibleReplies);
            result.add(dto);
        }
        return result;
    }

    @Override
    public CommentResDto addComment(Long boardId, CommentReqDto dto, Long memberNo) {
        Member member = member(memberNo);
        schoolVerificationService.requireSchoolVerified(member);          // 댓글도 학교 인증 후 (관리자 예외)
        Board board = boardAccess.readable(boardId, member, true);         // 글 행 잠금
        boardAccess.requireWritable(board, member);

        Long parentId = null;
        if (dto.getParentCommentId() != null) {
            BoardComment parent = boardCommentRepository.findById(dto.getParentCommentId())
                    .filter(p -> p.getBoard().getBoardId().equals(boardId))
                    .filter(p -> BoardComment.STATUS_ACTIVE.equals(p.getStatus()))
                    .orElseThrow(() -> new BoardException("답글을 달 댓글이 없어요.", HttpStatus.NOT_FOUND));
            parentId = parent.getParentBoardCommentId() != null ? parent.getParentBoardCommentId() : parent.getBoardCommentId();
        }

        BoardComment comment = new BoardComment();
        comment.setBoard(board);
        comment.setMember(member);
        comment.setParentBoardCommentId(parentId);
        comment.setContent(checkContent(dto.getContent()));
        comment.setAnonymous(Board.TYPE_SECRET.equals(board.getBoardType()) || Boolean.TRUE.equals(dto.getAnonymous()));
        comment.setRegDate(LocalDateTime.now(clock));
        boardCommentRepository.save(comment);
        board.setCommentCount(board.getCommentCount() + 1);

        String label = comment.isAnonymous() ? anonymousLabel(board, memberNo, true) : null;
        return CommentResDto.visible(comment, label, true, false);
    }

    @Override
    public void deleteComment(Long boardId, Long commentId, Long memberNo) {
        Member member = member(memberNo);
        BoardComment comment = boardCommentRepository.findById(commentId)
                .filter(c -> c.getBoard().getBoardId().equals(boardId))
                .filter(c -> !BoardComment.STATUS_DELETED.equals(c.getStatus()))
                .orElseThrow(() -> new BoardException("댓글이 없어요.", HttpStatus.NOT_FOUND));
        if (!comment.getMember().getMemberNo().equals(memberNo) && !BoardAccess.isAdmin(member)) {
            throw new BoardException("본인 댓글만 지울 수 있어요.", HttpStatus.FORBIDDEN);
        }
        if (BoardComment.STATUS_ACTIVE.equals(comment.getStatus())) {
            Board board = comment.getBoard();
            board.setCommentCount(Math.max(0, board.getCommentCount() - 1));
        }
        comment.setStatus(BoardComment.STATUS_DELETED);
        comment.setDeleteDate(LocalDateTime.now(clock));
    }

    @Override
    public int purgeDeleted() {
        LocalDateTime before = LocalDateTime.now(clock).minusDays(BoardServiceImpl.DELETED_KEEP_DAYS);
        int deleted = boardCommentRepository.purgeDeletedWithoutReplies(before);      // 답글
        deleted += boardCommentRepository.purgeDeletedWithoutReplies(before);         // 답글이 다 지워진 원 댓글
        return deleted + boardCommentRepository.blankDeletedBefore(before);
    }

    @Override
    public void onWithdraw(Long memberNo) {
        List<Long> boardIds = boardCommentRepository.findBoardIdsCommentedBy(memberNo);
        if (boardIds.isEmpty()) return;
        boardCommentRepository.deleteWithoutRepliesOf(memberNo);
        boardCommentRepository.deleteWithoutRepliesOf(memberNo);                       // 내 답글만 달려 있던 내 댓글
        boardCommentRepository.blankAllOf(memberNo, LocalDateTime.now(clock));         // 다른 사람 답글이 달린 내 댓글은 자리만
        boardRepository.recountComments(boardIds);
    }

    // 화면에 낼 댓글: 보이는 상태, 정지 회원 댓글 아님 (관리자는 신고로 숨긴 댓글·정지 회원 댓글도 봄)
    private boolean visible(BoardComment c, boolean admin) {
        return (BoardComment.STATUS_ACTIVE.equals(c.getStatus()) || (admin && BoardComment.STATUS_HIDDEN.equals(c.getStatus())))
                && (admin || !Member.STATUS_SUSPENDED.equals(c.getMember().getStatus()));
    }

    private CommentResDto toResDto(BoardComment c, Board board, Map<Long, Integer> anonymousNos, Long viewerNo, Set<Long> liked) {
        Long writerNo = c.getMember().getMemberNo();
        String label = null;
        if (c.isAnonymous()) {
            label = writerNo.equals(board.getMember().getMemberNo()) ? WRITER_LABEL : "익명" + anonymousNos.getOrDefault(writerNo, 0);
        }
        return CommentResDto.visible(c, label, writerNo.equals(viewerNo), liked.contains(c.getBoardCommentId()));
    }

    // 익명 표시: 글쓴이면 "글쓴이", 아니면 그 글에서의 번호 (없으면 다음 번호를 받음. 글 행을 잠근 상태라 겹치지 않음)
    private String anonymousLabel(Board board, Long memberNo, boolean assign) {
        if (memberNo.equals(board.getMember().getMemberNo())) return WRITER_LABEL;
        BoardAnonymous anon = boardAnonymousRepository.findByBoardIdAndMemberNo(board.getBoardId(), memberNo).orElse(null);
        if (anon == null && assign) {
            anon = new BoardAnonymous();
            anon.setBoardId(board.getBoardId());
            anon.setMemberNo(memberNo);
            anon.setAnonymousNo(boardAnonymousRepository.maxNo(board.getBoardId()) + 1);
            boardAnonymousRepository.save(anon);
        }
        return anon == null ? "익명" : "익명" + anon.getAnonymousNo();
    }

    private String checkContent(String value) {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) throw new BoardException("댓글 내용을 입력해 주세요.");
        if (text.codePointCount(0, text.length()) > CONTENT_MAX) throw new BoardException("댓글은 " + CONTENT_MAX + "자 이하로 입력해 주세요.");
        contactPatternChecker.findContact(text, ContactPatternChecker.Mode.COMMUNITY).ifPresent(found -> {
            throw new BoardException(ContactPatternChecker.rejectMessage(found));
        });
        return text;
    }

    private Member member(Long memberNo) {
        return memberRepository.findById(memberNo).orElseThrow(() -> new MemberException("회원 번호 없음"));
    }
}
