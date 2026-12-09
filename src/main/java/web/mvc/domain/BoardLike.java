package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 글 공감 (한 사람 한 번, U3-3). 넣고 지우는 건 리포지토리 쿼리(INSERT IGNORE)로 해서 엔티티는 조회용
@Entity
@Table(name = "board_like")
@Getter @Setter @NoArgsConstructor
public class BoardLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "board_like_id")
    private Long boardLikeId;

    @Column(name = "board_id", nullable = false)
    private Long boardId;

    @Column(name = "member_no", nullable = false)
    private Long memberNo;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
