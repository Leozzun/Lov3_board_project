package web.mvc.service;

import web.mvc.dto.place.PlaceReqDto;
import web.mvc.dto.place.PlaceResDto;

import java.util.List;

public interface PlaceService {

    List<PlaceResDto> getAllPlaces();

    List<PlaceResDto> searchPlaces(String keyword);

    PlaceResDto getPlace(Long placeId);

    // adminNo: 사진을 올린 관리자 (본인이 올린 임시 키만 사용 가능)
    PlaceResDto addPlace(PlaceReqDto placeReqDto, Long adminNo);

    PlaceResDto updatePlace(PlaceReqDto placeReqDto, Long placeId, Long adminNo);

    void deletePlace(Long placeId);
}
