package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 학교의 학과 한 줄 (U4-7, V47). 학과 입력칸 목록에 씀. nameKey = DepartmentKey.of(이름), 학교 안에서 하나
@Entity
@Table(name = "school_department")
@Getter @Setter @NoArgsConstructor
public class SchoolDepartment {

    public static final String SOURCE_PUBLIC = "PUBLIC";   // 공공데이터(대학알리미)로 넣은 것
    public static final String SOURCE_ADMIN = "ADMIN";     // 관리자가 추가한 것

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "school_department_id")
    private Long schoolDepartmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "school_id", nullable = false)
    private School school;

    @Column(name = "department_name", nullable = false, length = 50)
    private String departmentName;

    @Column(name = "name_key", nullable = false, length = 60)
    private String nameKey;

    @Column(name = "source", nullable = false, length = 10)
    private String source;

    @Column(name = "hidden", nullable = false)
    private boolean hidden = false;        // 목록·검색에서 뺌 (이미 고른 회원은 그대로)

    @Column(name = "academy_major_code", length = 20)
    private String academyMajorCode;       // 대학알리미 학과코드 (매년 갱신할 때 맞추기용)

    @Column(name = "last_seen_date")
    private LocalDate lastSeenDate;        // 마지막으로 공시 자료에 보인 날

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    @Column(name = "mod_date", nullable = false)
    private LocalDateTime modDate;
}
