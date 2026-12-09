package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 차단 (U5-2). 매칭에서 서로 제외 (차단한 쪽·당한 쪽 모두)
@Entity
@Table(name = "member_block")
@Getter @Setter @NoArgsConstructor
public class MemberBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_block_id")
    private Long memberBlockId;

    @Column(name = "member_no", nullable = false)
    private Long memberNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocked_member_no", nullable = false)
    private Member blocked;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
