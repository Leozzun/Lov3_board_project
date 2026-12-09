package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

// 신고 한 건 (U3-4, SPEC 13). 같은 사람이 같은 대상을 신고하면 1번 (유니크 키)
@Entity
@Table(name = "report")
@Getter @Setter @NoArgsConstructor
public class Report {

    public static final String TARGET_BOARD = "BOARD";
    public static final String TARGET_COMMENT = "COMMENT";
    public static final String TARGET_MEMBER = "MEMBER";
    public static final List<String> TARGET_TYPES = List.of(TARGET_BOARD, TARGET_COMMENT, TARGET_MEMBER);

    // 사유: 연락처 유도, 욕설·혐오, 성희롱, 사칭·가짜 프로필, 금전 요구, 기타 (노쇼는 과팅이 생기는 U5에서)
    public static final String REASON_ETC = "ETC";
    public static final List<String> REASONS = List.of("CONTACT", "ABUSE", "SEXUAL", "IMPERSONATION", "MONEY", REASON_ETC);

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_HANDLED = "HANDLED";

    // 관리자 처리: 숨김 / 복구(숨김 해제) / 삭제(30일 보관) / 문제 없음(그대로 두고 처리 완료)
    public static final String ACTION_HIDE = "HIDE";
    public static final String ACTION_RESTORE = "RESTORE";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_DISMISS = "DISMISS";
    public static final List<String> ACTIONS = List.of(ACTION_HIDE, ACTION_RESTORE, ACTION_DELETE, ACTION_DISMISS);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "report_id")
    private Long reportId;

    @Column(name = "target_type", nullable = false, length = 20)
    private String targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "member_no", nullable = false)
    private Long memberNo;                  // 신고한 회원

    @Column(name = "reason", nullable = false, length = 30)
    private String reason;

    @Column(name = "detail", length = 500)
    private String detail;

    @Column(name = "counted", nullable = false)
    private boolean counted;                // 신고할 때 학교 인증 회원이었는지 (자동 숨김 숫자에는 이것만 셈)

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_PENDING;

    @Column(name = "handled_action", length = 20)
    private String handledAction;

    @Column(name = "handler_member_no")
    private Long handlerMemberNo;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    @Column(name = "handled_date")
    private LocalDateTime handledDate;
}
