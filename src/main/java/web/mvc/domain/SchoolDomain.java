package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 학교 메일 도메인 (학교당 여러 개). 기본은 정확히 일치, includeSubdomains면 하위 도메인도 인정
@Entity
@Table(name = "school_domain")
@Getter @Setter @NoArgsConstructor
public class SchoolDomain {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "school_domain_id")
    private Long schoolDomainId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "school_id", nullable = false)
    private School school;

    @Column(name = "domain", nullable = false, unique = true, length = 100)
    private String domain;                 // 소문자 (예: g.shingu.ac.kr)

    @Column(name = "include_subdomains", nullable = false)
    private boolean includeSubdomains = false;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;
}
