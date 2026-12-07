package web.mvc.dto.place;

import lombok.Getter;

import java.util.List;

// 관리자 AI 장소 추출 결과
@Getter
public class PlaceExtractResDto {

    private final String overallRegion;
    private final List<ExtractedPlaceResDto> items;
    private final long elapsedMs;

    public PlaceExtractResDto(String overallRegion, List<ExtractedPlaceResDto> items, long elapsedMs) {
        this.overallRegion = overallRegion;
        this.items = items;
        this.elapsedMs = elapsedMs;
    }
}
