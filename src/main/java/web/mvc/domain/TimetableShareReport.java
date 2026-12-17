package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 공유 시간표 신고 (V45, SPEC 7-6). 묶음(같은 내용)마다 회원당 1번. 신고 1년 뒤나 신고한 회원이 탈퇴하면 삭제
@Entity
@Table(name = "timetable_share_report")
@Getter @Setter @NoArgsConstructor
public class TimetableShareReport {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_HANDLED = "HANDLED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "timetable_share_report_id")
    private Long timetableShareReportId;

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

    @Column(name = "member_no", nullable = false)
    private Long memberNo;

    @Column(name = "status", nullable = false, length = 10)
    private String status = STATUS_PENDING;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
