package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 학과 별칭 (U4-7, V47): 이 학교에서 이 비교값(직접 입력한 이름이나 합친 학과의 이름)은 목록의 그 학과로 봄. 관리자 "합치기"가 넣음
@Entity
@Table(name = "school_department_alias")
@Getter @Setter @NoArgsConstructor
public class SchoolDepartmentAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "school_department_alias_id")
    private Long schoolDepartmentAliasId;

    @Column(name = "school_id", nullable = false)
    private Long schoolId;

    @Column(name = "alias_key", nullable = false, length = 60)
    private String aliasKey;               // DepartmentKey.of(이름)

    @Column(name = "school_department_id", nullable = false)
    private Long schoolDepartmentId;       // 합쳐서 볼 학과

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
