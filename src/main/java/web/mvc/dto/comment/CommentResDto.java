package web.mvc.dto.comment;

import lombok.Getter;
import web.mvc.domain.BoardComment;
import web.mvc.dto.member.MemberPublicResDto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 댓글 응답. 익명이면 member 없이 writerLabel("익명1"·"글쓴이"), 삭제·숨김 댓글은 답글이 있을 때만 자리(deleted)로
@Getter
public class CommentResDto {

    private final Long commentId;
    private final Long parentCommentId;
    private final String content;            // 삭제·숨김이면 null
    private final boolean anonymous;
    private final String writerLabel;        // 익명일 때만
    private final MemberPublicResDto member; // 실명일 때만
    private final boolean mine;
    private final boolean deleted;           // "삭제된 댓글이에요" 자리
    private final boolean hidden;            // 신고로 숨긴 댓글 (관리자에게만 내용과 함께 옴)
    private final int likeCount;
    private final boolean liked;             // 보는 사람이 공감했는지
    private final LocalDateTime regDate;
    private final List<CommentResDto> replies = new ArrayList<>();

    private CommentResDto(BoardComment c, String writerLabel, boolean mine, boolean deleted, boolean liked) {
        this.commentId = c.getBoardCommentId();
        this.parentCommentId = c.getParentBoardCommentId();
        this.deleted = deleted;
        this.hidden = !deleted && BoardComment.STATUS_HIDDEN.equals(c.getStatus());
        this.content = deleted ? null : c.getContent();
        this.anonymous = !deleted && c.isAnonymous();
        this.writerLabel = deleted || !c.isAnonymous() ? null : writerLabel;
        this.member = deleted || c.isAnonymous() ? null : new MemberPublicResDto(c.getMember());
        this.mine = !deleted && mine;
        this.likeCount = deleted ? 0 : c.getLikeCount();
        this.liked = !deleted && liked;
        this.regDate = c.getRegDate();
    }

    public static CommentResDto visible(BoardComment c, String writerLabel, boolean mine, boolean liked) {
        return new CommentResDto(c, writerLabel, mine, false, liked);
    }

    public static CommentResDto placeholder(BoardComment c) {
        return new CommentResDto(c, null, false, true, false);
    }
}
