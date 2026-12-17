package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 관리자가 숨긴 시간표 묶음·과목 (V46, SPEC 7-6). 내용 기준이라 다른 회원이 같은 내용을 다시 넣어도 안 보임. 지우면 = 해제. 회원 정보 없음
@Entity
@Table(name = "timetable_catalog_hidden")
@Getter @Setter @NoArgsConstructor
public class TimetableCatalogHidden {

    public static final String KIND_BUNDLE = "BUNDLE";    // 시간표 묶음 (학과마다)
    public static final String KIND_COURSE = "COURSE";    // 과목 (학교 전체, departmentKey는 빈 글)

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "timetable_catalog_hidden_id")
    private Long timetableCatalogHiddenId;

    @Column(name = "kind", nullable = false, length = 10)
    private String kind;

    @Column(name = "school_id", nullable = false)
    private Long schoolId;

    @Column(name = "year", nullable = false)
    private int year;

    @Column(name = "term", nullable = false, length = 10)
    private String term;

    @Column(name = "department_key", nullable = false, length = 60)
    private String departmentKey = "";

    @Column(name = "content_key", nullable = false, length = 64, columnDefinition = "char(64)")
    private String contentKey;              // BUNDLE은 TimetableShareHash.of, COURSE는 TimetableShareHash.courseKey

    @Column(name = "key_version", nullable = false)
    private int keyVersion;                 // 비교값 규칙 번호 (TimetableShareHash.VERSION)

    @Column(name = "summary", nullable = false, length = 200)
    private String summary;                 // 관리자 화면용 과목 이름

    @Column(name = "hidden_date", nullable = false)
    private LocalDateTime hiddenDate;
}
