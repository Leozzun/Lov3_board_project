package web.mvc.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

// 활동 지역 (시/도 + 시/군/구). 목록은 Flyway 시드로만 관리, 사용자 자유 입력 불가
// 수도권은 시/군/구 단위, 비수도권은 시/도 단위 한 줄(sigungu = WHOLE_SIDO, V18)
@Entity
@Table(name = "region")
@Getter @Setter @NoArgsConstructor
public class Region {

    // 시/도 전체를 뜻하는 sigungu 값 (비수도권)
    public static final String WHOLE_SIDO = "전체";

    // 시/도 짧은 이름 (화면 표시). 앞 두 글자로 안 되는 도만
    private static final Map<String, String> SIDO_SHORT = Map.of(
            "충청북도", "충북", "충청남도", "충남",
            "전라남도", "전남", "경상북도", "경북", "경상남도", "경남");

    // Google 주소에 예전 이름으로 나올 수 있는 시/도 (지역 추천 매칭용)
    public static final Map<String, List<String>> SIDO_OLD_NAMES = Map.of(
            "강원특별자치도", List.of("강원도"),
            "전북특별자치도", List.of("전라북도"),
            "제주특별자치도", List.of("제주도"));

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

    // 화면 표시 이름 (예: "서울 성동구", "경기 수원시", 시/도 단위는 "부산", "경남")
    public String getDisplayName() {
        String shortSido = SIDO_SHORT.getOrDefault(sido, sido.substring(0, 2));
        return isWholeSido() ? shortSido : shortSido + " " + sigungu;
    }

    public boolean isWholeSido() {
        return WHOLE_SIDO.equals(sigungu);
    }
}
