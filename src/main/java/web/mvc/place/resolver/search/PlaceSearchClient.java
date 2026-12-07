package web.mvc.place.resolver.search;

import web.mvc.place.resolver.core.PlaceCandidate;
import java.util.List;

/** 검색어 → 후보 장소 목록. 구현체: GooglePlaceSearchClient (Places API (New) Text Search) */
public interface PlaceSearchClient {

    List<PlaceCandidate> search(String query);

    /** 키 같은 설정이 있는지 (없으면 AI 추출 전에 바로 거절해서 AI 한도를 아낌) */
    default boolean isConfigured() {
        return true;
    }
}
