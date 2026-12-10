package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

// 미팅 노쇼 신고 (U5-4, V41, SPEC 9-10). 같은 매칭 참가자만, 미팅 시각부터 24시간 안. 서로 다른 신고자 2명 이상 → 대상 경고 2회
// 확정되지 않은 신고는 효력 없이 기록만 남음. 신고자는 상대에게 알리지 않음. 넣기는 INSERT IGNORE(MeetingNoShowReportRepository)
@Entity
@Table(name = "meeting_noshow_report")
@Getter
@NoArgsConstructor
public class MeetingNoShowReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "meeting_noshow_report_id")
    private Long meetingNoShowReportId;

    @Column(name = "meeting_match_id", nullable = false)
    private Long meetingMatchId;

    @Column(name = "reporter_member_no", nullable = false)
    private Long reporterMemberNo;

    @Column(name = "target_member_no", nullable = false)
    private Long targetMemberNo;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
