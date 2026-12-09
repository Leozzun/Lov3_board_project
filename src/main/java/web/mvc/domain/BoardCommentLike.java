package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 댓글 공감 (한 사람 한 번, U3-3)
@Entity
@Table(name = "board_comment_like")
@Getter @Setter @NoArgsConstructor
public class BoardCommentLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "board_comment_like_id")
    private Long boardCommentLikeId;

    @Column(name = "board_comment_id", nullable = false)
    private Long boardCommentId;

    @Column(name = "member_no", nullable = false)
    private Long memberNo;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
