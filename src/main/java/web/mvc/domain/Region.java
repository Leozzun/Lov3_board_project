package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 활동 지역 (시/도 + 시/군/구). 목록은 Flyway 시드로만 관리, 사용자 자유 입력 불가
@Entity
@Table(name = "region")
@Getter @Setter @NoArgsConstructor
public class Region {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "region_id")
    private Long regionId;

    @Column(name = "sido", nullable = false, length = 20)
    private String sido;           // 서울특별시 / 인천광역시 / 경기도

    @Column(name = "sigungu", nullable = false, length = 30)
    private String sigungu;        // 성동구 / 수원시 ...

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    // 화면 표시 이름 (예: "서울 성동구", "경기 수원시")
    public String getDisplayName() {
        return sido.substring(0, 2) + " " + sigungu;
    }
}
