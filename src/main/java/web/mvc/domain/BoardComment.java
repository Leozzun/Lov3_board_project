package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 게시글 댓글·답글 (U3-2). 답글은 1단계 (parent는 항상 최상위 댓글)
@Entity
@Table(name = "board_comment")
@Getter @Setter @NoArgsConstructor
public class BoardComment {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_HIDDEN = "HIDDEN";     // 신고 자동 숨김 (U3-4)
    public static final String STATUS_DELETED = "DELETED";   // 본인·관리자 삭제, 30일 보관

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "board_comment_id")
    private Long boardCommentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "board_id", nullable = false)
    private Board board;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no", nullable = false)
    private Member member;

    @Column(name = "parent_board_comment_id")
    private Long parentBoardCommentId;

    @Column(name = "content", nullable = false, length = 1000)
    private String content;

    @Column(name = "anonymous", nullable = false)
    private boolean anonymous;

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    @Column(name = "delete_date")
    private LocalDateTime deleteDate;

    @Column(name = "like_count", nullable = false)
    private int likeCount;
}
