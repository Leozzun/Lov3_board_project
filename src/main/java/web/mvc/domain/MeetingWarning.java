package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 미팅 경고 (U5-3부터 쌓음, SPEC 9-10). 90일 안 합이 3회면 30일 신청 제한 (MeetingWarningService, U5-4)
@Entity
@Table(name = "meeting_warning")
@Getter @Setter @NoArgsConstructor
public class MeetingWarning {

    public static final String REASON_LINK_MISSED = "LINK_MISSED";   // 1회
    public static final String REASON_LATE_CANCEL = "LATE_CANCEL";   // 1회 (U5-4)
    public static final String REASON_NO_SHOW = "NO_SHOW";           // 2회 (U5-4)

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "meeting_warning_id")
    private Long meetingWarningId;

    @Column(name = "member_no", nullable = false)
    private Long memberNo;

    @Column(name = "reason", nullable = false, length = 20)
    private String reason;

    @Column(name = "count", nullable = false)
    private int count;

    @Column(name = "meeting_match_id")
    private Long meetingMatchId;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    @Column(name = "canceled_date")
    private LocalDateTime canceledDate;

    public MeetingWarning(Long memberNo, String reason, int count, Long meetingMatchId, LocalDateTime regDate) {
        this.memberNo = memberNo;
        this.reason = reason;
        this.count = count;
        this.meetingMatchId = meetingMatchId;
        this.regDate = regDate;
    }
}
