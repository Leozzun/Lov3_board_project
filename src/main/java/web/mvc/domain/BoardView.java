package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

// 조회수 중복 확인 (같은 회원·같은 글·같은 날 1번, U3-3). 오늘 이전 기록은 매일 04:30에 삭제
@Entity
@Table(name = "board_view")
@Getter @Setter @NoArgsConstructor
public class BoardView {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "board_view_id")
    private Long boardViewId;

    @Column(name = "board_id", nullable = false)
    private Long boardId;

    @Column(name = "member_no", nullable = false)
    private Long memberNo;

    @Column(name = "view_date", nullable = false)
    private LocalDate viewDate;
}
