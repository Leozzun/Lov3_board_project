package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 같은 글 안의 익명 번호 (회원마다 하나, 한 번 받으면 고정). 글쓴이는 번호 없이 "글쓴이"
@Entity
@Table(name = "board_anonymous")
@Getter @Setter @NoArgsConstructor
public class BoardAnonymous {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "board_anonymous_id")
    private Long boardAnonymousId;

    @Column(name = "board_id", nullable = false)
    private Long boardId;

    @Column(name = "member_no", nullable = false)
    private Long memberNo;

    @Column(name = "anonymous_no", nullable = false)
    private int anonymousNo;
}
