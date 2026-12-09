package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// 학점 계산기 설정 (U4-3). 회원당 1줄, 없으면 기본값(만점 4.5, 졸업 목표 없음)
@Entity
@Table(name = "grade_setting")
@Getter @Setter @NoArgsConstructor
public class GradeSetting {

    @Id
    @Column(name = "member_no")
    private Long memberNo;

    @Column(name = "grade_scale", nullable = false, precision = 2, scale = 1)
    private BigDecimal gradeScale;

    @Column(name = "graduation_credit")
    private Integer graduationCredit;       // NULL = 목표 없음 (진행률 숨김)

    @Column(name = "mod_date", nullable = false)
    private LocalDateTime modDate;
}
