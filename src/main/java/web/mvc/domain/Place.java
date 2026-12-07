package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.Set;

@Entity
@Table(name = "place")
@Getter @Setter @NoArgsConstructor
public class Place {

    // place_category 값 (관리자가 확정할 때 고름)
    public static final Set<String> CATEGORIES = Set.of("CAFE", "FOOD", "BAR", "CULTURE", "ATTRACTION", "ETC");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "place_id")
    private Long placeId;

    @Column(name = "place_name", nullable = false, length = 100)
    private String placeName;

    @Column(name = "place_img")
    private String placeImg;               // 장소 이미지 URL

    @Column(name = "place_info", length = 500)
    private String placeInfo;              // 장소 설명

    // ── AI로 확정한 Google 장소 (7단계). 수동 장소는 아래가 모두 null ──
    @Column(name = "google_place_id", unique = true, length = 300)
    private String googlePlaceId;          // Google place_id만 저장. 이름·주소·좌표는 보여줄 때 조회

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "region_id")
    private Region region;                 // 장소 탭 지역 필터

    @Column(name = "place_category", length = 20)
    private String placeCategory;          // CATEGORIES 중 하나

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_no")
    private Member member;                 // 등록한 관리자

    @CreationTimestamp
    @Column(name = "reg_date", updatable = false)
    private LocalDateTime regDate;
}
