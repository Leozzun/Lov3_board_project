package web.mvc.service;

import web.mvc.dto.place.PlaceGoogleResDto;
import web.mvc.dto.place.PlaceReqDto;
import web.mvc.dto.place.PlaceResDto;

import java.util.List;

public interface PlaceService {

    // 장소 탭 목록: 이름(선택)·지역 여러 개(비면 전체)·카테고리(선택), 최근 등록순
    List<PlaceResDto> getPlaces(String keyword, List<Long> regionIds, String category);

    PlaceResDto getPlace(Long placeId);

    // adminNo: 사진을 올린 관리자 (본인이 올린 임시 키만 사용 가능)
    PlaceResDto addPlace(PlaceReqDto placeReqDto, Long adminNo);

    PlaceResDto updatePlace(PlaceReqDto placeReqDto, Long placeId, Long adminNo);

    void deletePlace(Long placeId);

    // 장소 상세의 Google 정보 (로그인 회원, Details Essentials, 저장 안 함). 못 가져오면 available=false + 이유
    PlaceGoogleResDto getGoogleInfo(Long placeId, Long memberNo);
}
