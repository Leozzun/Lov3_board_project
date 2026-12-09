package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 우리 학교 추가 요청 (지원 안 하는 메일 도메인, 회원당 도메인 1줄). 메일 원문은 저장하지 않음
// 가입 화면에서 한 요청은 회원이 없음(member_no NULL, V33), 처리 전인 같은 도메인은 1줄만
@Entity
@Table(name = "school_domain_request")
@Getter @Setter @NoArgsConstructor
public class SchoolDomainRequest {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_LINKED = "LINKED";      // 기존 학교에 도메인 연결
    public static final String STATUS_CREATED = "CREATED";    // 새 학교로 추가
    public static final String STATUS_IGNORED = "IGNORED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "school_domain_request_id")
    private Long schoolDomainRequestId;

    @Column(name = "domain", nullable = false, length = 100)
    private String domain;

    @Column(name = "member_no")
    private Long memberNo;

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_PENDING;

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    @Column(name = "handled_date")
    private LocalDateTime handledDate;
}
