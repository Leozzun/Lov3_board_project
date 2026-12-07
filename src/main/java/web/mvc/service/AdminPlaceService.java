package web.mvc.service;

import web.mvc.dto.place.GoogleCandidateResDto;
import web.mvc.dto.place.GooglePlacesStatusResDto;
import web.mvc.dto.place.PlaceConfirmReqDto;
import web.mvc.dto.place.PlaceConfirmResDto;
import web.mvc.dto.place.PlaceExtractResDto;

import java.util.List;

public interface AdminPlaceService {

    // 글 → AI 장소 추출 → Google 검색 → 점수·신뢰도 (저장 없음)
    PlaceExtractResDto extract(String text);

    // LOW/NOT_FOUND용 Google 직접 검색 (검색어 1개 = Text Search 1회)
    List<GoogleCandidateResDto> searchGoogle(String query);

    // 확정: google_place_id + 관리자가 확인한 이름·지역·카테고리 저장. 이미 있으면 재사용
    List<PlaceConfirmResDto> confirm(Long adminNo, PlaceConfirmReqDto dto);

    GooglePlacesStatusResDto googleStatus();
}
