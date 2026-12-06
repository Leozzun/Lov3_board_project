package web.mvc.dto.region;

import lombok.Getter;
import web.mvc.domain.Region;

// 지역 응답 DTO
@Getter
public class RegionResDto {

    private Long regionId;
    private String sido;
    private String sigungu;
    private String name;        // 화면 표시 이름 ("서울 성동구")

    public RegionResDto(Region region) {
        this.regionId = region.getRegionId();
        this.sido = region.getSido();
        this.sigungu = region.getSigungu();
        this.name = region.getDisplayName();
    }
}
