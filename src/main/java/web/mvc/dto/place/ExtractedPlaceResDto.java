package web.mvc.dto.place;

import lombok.Getter;

import java.util.List;

// 글에서 뽑은 장소 하나 + 신뢰도 + 후보 (HIGH: 1위 미리 선택, MEDIUM: 후보 중 선택, LOW/NOT_FOUND: 직접 검색)
@Getter
public class ExtractedPlaceResDto {

    private final String name;                // 글에 적힌 이름 (확정할 때 이름 기본값)
    private final String region;
    private final String category;
    private final String evidence;
    private final String confidence;          // HIGH / MEDIUM / LOW / NOT_FOUND
    private final boolean searchLimited;      // 오늘 Google 검색 한도 때문에 일부(또는 전부) 검색 못 함
    private final List<GoogleCandidateResDto> candidates;

    public ExtractedPlaceResDto(String name, String region, String category, String evidence, String confidence,
                                boolean searchLimited, List<GoogleCandidateResDto> candidates) {
        this.name = name;
        this.region = region;
        this.category = category;
        this.evidence = evidence;
        this.confidence = confidence;
        this.searchLimited = searchLimited;
        this.candidates = candidates;
    }
}
