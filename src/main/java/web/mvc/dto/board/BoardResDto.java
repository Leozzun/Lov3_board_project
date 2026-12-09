package web.mvc.dto.board;

import lombok.Getter;
import web.mvc.domain.Board;
import web.mvc.dto.member.MemberProfileResDto;
import web.mvc.dto.member.MemberPublicResDto;

import java.time.LocalDateTime;
import java.util.List;

// 게시글 응답 DTO
@Getter
public class BoardResDto {

    private Long boardId;
    private String title;
    private String content;
    private int viewCount;
    private int commentCount;
    private int likeCount;
    private boolean liked;             // 보는 사람이 공감했는지
    private String scope;              // SCHOOL / ALL
    private String boardType;
    private String schoolName;         // 우리 학교 게시판이면 그 학교
    private boolean anonymous;
    private boolean mine;              // 보는 사람이 작성자인지 (익명 글도 수정·삭제 버튼을 보여주려고)
    private boolean hidden;            // 신고로 숨겨진 글 (내 글 목록·관리자만 보임, U3-4)
    private MemberPublicResDto member; // 작성자 프로필 (로그인 사용자에게는 MemberProfileResDto). 익명이면 null
    private LocalDateTime regDate;
    private LocalDateTime updateDate;

    // loggedIn: 보는 사람이 로그인했는지 (비로그인이면 공개 프로필만)
    // writerPhotoUrls: 서비스에서 만든 서명 URL (비로그인·익명이면 빈 목록)
    public BoardResDto(Board board, boolean loggedIn, List<String> writerPhotoUrls, Long viewerNo, boolean liked) {
        this.boardId = board.getBoardId();
        this.title = board.getTitle();
        this.content = board.getContent();
        this.viewCount = board.getViewCount();
        this.commentCount = board.getCommentCount();
        this.likeCount = board.getLikeCount();
        this.liked = liked;
        this.scope = board.getSchool() == null ? "ALL" : "SCHOOL";
        this.boardType = board.getBoardType();
        this.schoolName = board.getSchool() == null ? null : board.getSchool().getSchoolName();
        this.anonymous = board.isAnonymous();
        this.mine = viewerNo != null && viewerNo.equals(board.getMember().getMemberNo());
        this.hidden = Board.STATUS_HIDDEN.equals(board.getStatus());
        if (!board.isAnonymous()) {
            this.member = loggedIn ? new MemberProfileResDto(board.getMember(), writerPhotoUrls) : new MemberPublicResDto(board.getMember());
        }
        this.regDate = board.getRegDate();
        this.updateDate = board.getUpdateDate();
    }
}
