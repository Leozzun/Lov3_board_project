package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 매칭 한 건 (U5-2, SPEC 9-4·9-5). 대표 = 두 팀 합쳐 가장 먼저 신청한 사람
@Entity
@Table(name = "meeting_match")
@Getter @Setter @NoArgsConstructor
public class MeetingMatch {

    public static final String STATUS_PENDING_LINK = "PENDING_LINK";   // 대표가 오픈채팅 링크를 올리기 전 (U5-3)
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_CANCELED = "CANCELED";

    public static final String CANCEL_LINK_MISSED = "LINK_MISSED";     // 마감까지 링크 없음 (U5-3)
    public static final String CANCEL_MEMBER_LEFT = "MEMBER_LEFT";     // 참가자가 매칭 후 취소 (U5-4)

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "meeting_match_id")
    private Long meetingMatchId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_id", nullable = false)
    private Meeting meeting;

    @Column(name = "status", nullable = false, length = 15)
    private String status = STATUS_PENDING_LINK;

    @Column(name = "leader_member_no", nullable = false)
    private Long leaderMemberNo;

    @Column(name = "link_deadline", nullable = false)
    private LocalDateTime linkDeadline;     // MeetingSettings.linkDeadline (매칭 + 12시간, 새벽이면 12:00, 모임 24시간 전을 넘지 않음)

    @Column(name = "open_chat_url", length = 255)
    private String openChatUrl;             // 대표가 올린 카카오 오픈채팅 링크 (U5-3)

    @Column(name = "link_date")
    private LocalDateTime linkDate;

    @Column(name = "cafe_place_id", length = 255)
    private String cafePlaceId;             // 대표가 고른 카페 (place_id만)

    @Column(name = "cancel_reason", length = 20)
    private String cancelReason;

    @Column(name = "cancel_date")
    private LocalDateTime cancelDate;

    @Column(name = "team_a_key", nullable = false, length = 30)
    private String teamAKey;                // 과팅 학과 이름 / 학팅 school_id

    @Column(name = "team_b_key", nullable = false, length = 30)
    private String teamBKey;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    @Column(name = "mod_date", nullable = false)
    private LocalDateTime modDate;

    @OneToMany(mappedBy = "match", cascade = CascadeType.PERSIST)
    private List<MeetingMatchMember> members = new ArrayList<>();
}
