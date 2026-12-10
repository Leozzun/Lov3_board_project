package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 학교 (UNIV3 U2). 지우지 않고 active=false로 "사용 안 함" (이미 인증한 회원이 있어서)
@Entity
@Table(name = "school")
@Getter @Setter @NoArgsConstructor
public class School {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "school_id")
    private Long schoolId;

    @Column(name = "school_name", nullable = false, unique = true, length = 50)
    private String schoolName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "region_id", nullable = false)
    private Region region;                 // 학교 지역 (학팅 학교 고르기, 관리자 장소 지역)

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "meeting_enabled", nullable = false)
    private boolean meetingEnabled;        // 관리자가 켠 학교만 매주 과팅 초안 생성 (U5-1, 기본 꺼짐)

    @Column(name = "google_place_id", length = 255)
    private String googlePlaceId;          // 학교 위치 (추천 카페 기준, U5-3). place_id만 저장

    @Column(name = "reg_date", nullable = false)
    private LocalDateTime regDate;

    // 도메인 (읽기용. 저장·삭제는 SchoolDomainRepository로)
    @OneToMany(mappedBy = "school")
    @OrderBy("domain ASC")
    private List<SchoolDomain> domains = new ArrayList<>();
}
