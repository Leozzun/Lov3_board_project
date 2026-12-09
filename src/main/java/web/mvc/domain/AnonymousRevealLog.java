package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 익명 작성자 확인 기록 (U3-4, SPEC 8-4). 누가·언제·어떤 글·사유. 지우는 기능 없음
@Entity
@Table(name = "anonymous_reveal_log")
@Getter @Setter @NoArgsConstructor
public class AnonymousRevealLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "anonymous_reveal_log_id")
    private Long anonymousRevealLogId;

    @Column(name = "admin_member_no", nullable = false)
    private Long adminMemberNo;

    @Column(name = "target_type", nullable = false, length = 20)
    private String targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "writer_member_no", nullable = false)
    private Long writerMemberNo;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
