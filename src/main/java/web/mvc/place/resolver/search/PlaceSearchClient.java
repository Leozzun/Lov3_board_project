package web.mvc.place.resolver.search;

import web.mvc.place.resolver.core.PlaceCandidate;
import java.util.List;

/** 검색어 → 후보 장소 목록. 구현체: GooglePlaceSearchClient (Places API (New) Text Search) */
public interface PlaceSearchClient {

    List<PlaceCandidate> search(String query);
}
