package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 미팅 신청 (U5-2, SPEC 9-3). 혼자 신청, 한 사람 한 주에 하나 (DB UNIQUE: week_start + 진행 중일 때만 채워지는 생성 칼럼)
@Entity
@Table(name = "meeting_application")
@Getter @Setter @NoArgsConstructor
public class MeetingApplication {

    public static final String STATUS_WAITING = "WAITING";      // 짝 찾는 중
    public static final String STATUS_MATCHED = "MATCHED";
    public static final String STATUS_CANCELED = "CANCELED";
    public static final String STATUS_EXPIRED = "EXPIRED";      // 마감까지 짝 없음

    public static final String REASON_USER = "USER";                        // 본인 취소 (짝 전)
    public static final String REASON_NO_MATCH = "NO_MATCH";                // 마감까지 짝 없음
    public static final String REASON_MEETING_CANCELED = "MEETING_CANCELED"; // 관리자가 모임 취소
    public static final String REASON_LINK_MISSED = "LINK_MISSED";          // 대표인데 마감까지 오픈채팅 링크를 안 올림 (U5-3)
    public static final String REASON_MATCH_LEFT = "MATCH_LEFT";            // 본인이 매칭 후 취소 → 그 주 다시 신청 못 함 (U5-4)
    public static final String REASON_MATCH_CANCELED = "MATCH_CANCELED";    // 매칭이 취소됐는데 모임 이틀 전이 지나 풀로 못 돌아감 (U5-3)

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "meeting_application_id")
    private Long meetingApplicationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_id", nullable = false)
    private Meeting meeting;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no", nullable = false)
    private Member member;

    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @Column(name = "gender", nullable = false, length = 10)
    private String gender;              // 신청 당시

    @Column(name = "department", length = 50)
    private String department;          // 신청 당시 (과팅 필수)

    @Column(name = "department_key", length = 60)
    private String departmentKey;       // 신청 당시 학과 비교값 (DepartmentKeyService, U4-7). 과팅 매칭·신청 인원은 이 값으로 묶음

    @Column(name = "school_id", nullable = false)
    private Long schoolId;              // 신청 당시 (학팅 팀 기준)

    @Column(name = "status", nullable = false, length = 10)
    private String status = STATUS_WAITING;

    @Column(name = "cancel_reason", length = 20)
    private String cancelReason;

    @Column(name = "meeting_match_id")
    private Long meetingMatchId;

    @Column(name = "apply_date", nullable = false)
    private LocalDateTime applyDate;    // 처음 신청 시각 (풀로 돌아가도 그대로)

    @Column(name = "mod_date", nullable = false)
    private LocalDateTime modDate;
}
