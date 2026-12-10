package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// 미팅 모임 (U5-1, SPEC 9-2). 형태(2:2·3:3·4:4)마다 주 1개 풀. 과팅 = 학교 1개, 학팅 = 학교 2개 이상
@Entity
@Table(name = "meeting")
@Getter @Setter @NoArgsConstructor
public class Meeting {

    public static final String KIND_DEPT = "DEPT";        // 과팅
    public static final String KIND_SCHOOL = "SCHOOL";    // 학팅
    public static final List<String> KINDS = List.of(KIND_DEPT, KIND_SCHOOL);
    public static final List<Integer> TEAM_SIZES = List.of(2, 3, 4);

    // 초안 → 모집 중(승인) → 마감 → 끝. 승인 안 된 채 마감이 지난 초안·관리자 취소 = 취소
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_CLOSED = "CLOSED";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_CANCELED = "CANCELED";
    public static final List<String> STATUSES = List.of(STATUS_DRAFT, STATUS_OPEN, STATUS_CLOSED, STATUS_DONE, STATUS_CANCELED);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "meeting_id")
    private Long meetingId;

    @Column(name = "kind", nullable = false, length = 10)
    private String kind;

    @Column(name = "team_size", nullable = false)
    private int teamSize;

    @Column(name = "meet_at", nullable = false)
    private LocalDateTime meetAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;            // 만나는 시각 + 2시간(설정값). 노쇼 신고 기준 (U5-4)

    @Column(name = "apply_start")
    private LocalDateTime applyStart;       // 승인한 시각 (초안은 null)

    @Column(name = "apply_end", nullable = false)
    private LocalDateTime applyEnd;         // 모집 마감 = 기본 모임 이틀 전

    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;            // 만나는 날이 속한 주의 월요일 (한 사람 한 주에 하나, U5-2)

    @Column(name = "gender_cap", nullable = false)
    private int genderCap;                  // 성별마다 짝이 없는 대기 신청 상한

    @Column(name = "intro", length = 500)
    private String intro;

    @Column(name = "status", nullable = false, length = 10)
    private String status = STATUS_DRAFT;

    @Column(name = "auto_key", unique = true, length = 50)
    private String autoKey;                 // 과팅 자동 생성 중복 방지 'DEPT:{school}:{size}:{week}' (학팅·관리자 등록은 null)

    @Column(name = "reg_member_no")
    private Long regMemberNo;               // 등록한 관리자 (자동 생성이면 null)

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    @Column(name = "mod_date", nullable = false)
    private LocalDateTime modDate;

    @Column(name = "hidden_date")
    private LocalDateTime hiddenDate;       // 관리자 목록에서 숨긴 시각 (매칭이 있었던 취소 모임, V40). null = 보임

    @ManyToMany
    @JoinTable(name = "meeting_school",
            joinColumns = @JoinColumn(name = "meeting_id"),
            inverseJoinColumns = @JoinColumn(name = "school_id"))
    @OrderBy("schoolName ASC")
    private Set<School> schools = new LinkedHashSet<>();

    public static String autoKey(Long schoolId, int teamSize, LocalDate weekStart) {
        return KIND_DEPT + ":" + schoolId + ":" + teamSize + ":" + weekStart;
    }
}
