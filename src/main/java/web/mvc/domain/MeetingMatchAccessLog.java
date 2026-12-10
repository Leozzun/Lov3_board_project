package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

// 관리자가 노쇼 신고가 들어온 매칭을 열어 본 기록 (U5-4, V41, SPEC 9-5-2). 누가·언제·어떤 매칭. 지우는 기능 없음
@Entity
@Table(name = "meeting_match_access_log")
@Getter
@NoArgsConstructor
public class MeetingMatchAccessLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "meeting_match_access_log_id")
    private Long meetingMatchAccessLogId;

    @Column(name = "admin_member_no", nullable = false)
    private Long adminMemberNo;

    @Column(name = "meeting_match_id", nullable = false)
    private Long meetingMatchId;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    public MeetingMatchAccessLog(Long adminMemberNo, Long meetingMatchId, LocalDateTime regDate) {
        this.adminMemberNo = adminMemberNo;
        this.meetingMatchId = meetingMatchId;
        this.regDate = regDate;
    }
}
