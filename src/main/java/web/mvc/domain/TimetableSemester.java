package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

// 시간표 학기 (U4-1). 회원·연도·학기마다 1줄, 첫 과목을 넣을 때 만들어짐. 시간표는 나만 봄
@Entity
@Table(name = "timetable_semester")
@Getter @Setter @NoArgsConstructor
public class TimetableSemester {

    // term 값 (화면 순서: 1학기 → 여름 계절 → 2학기 → 겨울 계절)
    public static final String TERM_SPRING = "SPRING";   // 1학기
    public static final String TERM_SUMMER = "SUMMER";   // 여름 계절학기
    public static final String TERM_FALL = "FALL";       // 2학기
    public static final String TERM_WINTER = "WINTER";   // 겨울 계절학기
    public static final List<String> TERMS = List.of(TERM_SPRING, TERM_SUMMER, TERM_FALL, TERM_WINTER);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "timetable_semester_id")
    private Long timetableSemesterId;

    @Column(name = "member_no", nullable = false)
    private Long memberNo;

    @Column(name = "year", nullable = false)
    private int year;

    @Column(name = "term", nullable = false, length = 10)
    private String term;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
