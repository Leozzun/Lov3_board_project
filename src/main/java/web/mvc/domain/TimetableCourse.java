package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 시간표 과목 (U4-1). 한 과목에 시간대 여러 개(요일마다), 시간대가 없어도 됨(온라인·이전 학기 과목)
// 성적은 학점 계산기(U4-3, V36)에서만 쓰고 시간표 응답에는 넣지 않음
@Entity
@Table(name = "timetable_course")
@DynamicUpdate   // 바뀐 칸만 저장: 성적 저장과 과목 수정이 겹쳐도 서로의 값을 덮지 않게 (비교값이 과목 내용과 어긋나지 않음)
@Getter @Setter @NoArgsConstructor
public class TimetableCourse {

    // source 값: 어떻게 들어온 과목인지 (AI 입력은 U4-4·U4-5)
    public static final String SOURCE_MANUAL = "MANUAL";
    public static final String SOURCE_AI_TEXT = "AI_TEXT";
    public static final String SOURCE_AI_IMAGE = "AI_IMAGE";
    public static final String SOURCE_CATALOG = "CATALOG";   // 우리 과 시간표·과목 목록에서 넣음 (U4-6, V46)

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "timetable_course_id")
    private Long timetableCourseId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "timetable_semester_id", nullable = false)
    private TimetableSemester semester;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    // 과목 목록 비교값 (V46, SPEC 7-6). 학기에 목록 표시(shareSchoolId)가 있을 때만 씀
    @Column(name = "name_key", length = 60)
    private String nameKey;                 // 검색용 이름, TimetableShareHash.nameKey

    @Column(name = "course_key", length = 64, columnDefinition = "char(64)")
    private String courseKey;               // 이름+시간, TimetableShareHash.courseKey. 연락처가 있으면 NULL

    @Column(name = "professor", length = 30)
    private String professor;

    @Column(name = "room", length = 30)
    private String room;

    @Column(name = "credit", nullable = false, precision = 3, scale = 1)
    private BigDecimal credit;

    @Column(name = "major", nullable = false)
    private boolean major;

    // 학점 계산기 (U4-3, 나만 보기): 성적 글자 (NULL = 수강 중), 계산에서 빼기(재수강으로 대체된 과목 등)
    @Column(name = "grade", length = 3)
    private String grade;

    @Column(name = "exclude_from_gpa", nullable = false)
    private boolean excludeFromGpa;

    @Column(name = "color_index", nullable = false)
    private int colorIndex;                 // 화면 팔레트 번호 (0~9)

    @Column(name = "source", nullable = false, length = 10)
    private String source = SOURCE_MANUAL;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    @Column(name = "mod_date", nullable = false)
    private LocalDateTime modDate;

    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dayOfWeek ASC, startTime ASC")
    private List<TimetableCourseTime> times = new ArrayList<>();
}
