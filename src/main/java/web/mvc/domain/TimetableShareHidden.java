package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 숨긴 공유 시간표 묶음 (V45, SPEC 7-6). 같은 내용이 새로 공유돼도 숨김. 지우면 = 해제 (timetable_semester.share_hidden_id는 DB가 NULL로)
@Entity
@Table(name = "timetable_share_hidden")
@Getter @Setter @NoArgsConstructor
public class TimetableShareHidden {

    public static final String REASON_REPORT = "REPORT";    // 신고가 쌓여 자동으로
    public static final String REASON_ADMIN = "ADMIN";      // 관리자가 숨김

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "timetable_share_hidden_id")
    private Long timetableShareHiddenId;

    @Column(name = "school_id", nullable = false)
    private Long schoolId;

    @Column(name = "year", nullable = false)
    private int year;

    @Column(name = "term", nullable = false, length = 10)
    private String term;

    @Column(name = "department_key", nullable = false, length = 60)
    private String departmentKey;

    @Column(name = "share_hash", nullable = false, length = 64, columnDefinition = "char(64)")
    private String shareHash;

    @Column(name = "reason", nullable = false, length = 10)
    private String reason;

    @Column(name = "hidden_date", nullable = false)
    private LocalDateTime hiddenDate;
}
