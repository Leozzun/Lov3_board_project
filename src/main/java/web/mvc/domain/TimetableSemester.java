package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;
import java.util.List;

// 시간표 학기 (U4-1). 회원·연도·학기마다 1줄, 첫 과목을 넣을 때 만들어짐
// 관리자가 등록한 학과 시간표(V44)는 memberNo가 NULL이고 제목이 있음. 회원용 쿼리는 항상 회원 번호로 찾으므로 섞이지 않음
@Entity
@Table(name = "timetable_semester")
@DynamicUpdate   // 바뀐 칸만 저장: 동시에 바뀐 다른 칸을 옛 값으로 덮지 않게
@Getter @Setter @NoArgsConstructor
public class TimetableSemester {

    // term 값 (화면 순서: 1학기 → 여름 계절 → 2학기 → 겨울 계절)
    public static final String TERM_SPRING = "SPRING";   // 1학기
    public static final String TERM_SUMMER = "SUMMER";   // 여름 계절학기
    public static final String TERM_FALL = "FALL";       // 2학기
    public static final String TERM_WINTER = "WINTER";   // 겨울 계절학기
    public static final List<String> TERMS = List.of(TERM_SPRING, TERM_SUMMER, TERM_FALL, TERM_WINTER);

    // 관리자가 과목만 하나씩 등록한 행의 제목 (묶음이 아님). 묶음 제목으로는 못 씀
    public static final String TITLE_COURSES = "과목 목록";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "timetable_semester_id")
    private Long timetableSemesterId;

    @Column(name = "member_no")
    private Long memberNo;                  // NULL = 관리자 등록 학과 시간표

    @Column(name = "year", nullable = false)
    private int year;

    @Column(name = "term", nullable = false, length = 10)
    private String term;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    // 과목 목록 (V44·V46, SPEC 7-6): 목록에 셀 때만 값이 있음
    @Column(name = "share_school_id")
    private Long shareSchoolId;

    @Column(name = "share_department", length = 50)
    private String shareDepartment;

    @Column(name = "share_department_key", length = 60)
    private String shareDepartmentKey;      // DepartmentKey.of로만 만듦

    @Column(name = "share_hash", length = 64, columnDefinition = "char(64)")
    private String shareHash;               // 묶음 비교값 TimetableShareHash.of (묶음이 아니면 NULL)

    @Column(name = "share_key_version")
    private Integer shareKeyVersion;        // 비교값을 만든 규칙 번호 (TimetableShareHash.VERSION)

    @Column(name = "share_title", length = 30)
    private String shareTitle;              // 관리자 등록분만
}
