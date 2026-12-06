package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Place;
import web.mvc.dto.place.PlaceReqDto;
import web.mvc.dto.place.PlaceResDto;
import web.mvc.exception.PlaceException;
import web.mvc.repository.PlaceRepository;
import web.mvc.service.PlaceService;
import web.mvc.service.S3FileService;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class PlaceServiceImpl implements PlaceService {

    private final PlaceRepository placeRepository;
    private final S3FileService s3FileService;


    @Override
    public List<PlaceResDto> getAllPlaces() {

        return placeRepository.findAll().stream().map(this::toResDto).toList();
    }

    @Override
    public List<PlaceResDto> searchPlaces(String keyword) {

        return placeRepository.findByPlaceNameContaining(keyword).stream().map(this::toResDto).toList();
    }

    @Override
    public PlaceResDto getPlace(Long placeId) {

        Place  place = placeRepository.findById(placeId).orElseThrow(() -> new PlaceException("장소 없음"));

        return toResDto(place);
    }


    /////////////// 관리자용 장소 관리 /////////////

    @Override
    public PlaceResDto addPlace(PlaceReqDto placeReqDto) {

        Place place = new Place();
        place.setPlaceName(placeReqDto.getPlaceName());
        place.setPlaceImg(s3FileService.validateImageKey(null, placeReqDto.getPlaceImg(), "place"));
        place.setPlaceInfo(placeReqDto.getPlaceInfo());

        Place saved = placeRepository.save(place);

        return toResDto(saved);
    }

    @Override
    public PlaceResDto updatePlace(PlaceReqDto placeReqDto, Long placeId) {

        Place place = placeRepository.findById(placeId).orElseThrow(() -> new PlaceException("장소 수정 오류"));
        place.setPlaceName(placeReqDto.getPlaceName());
        place.setPlaceImg(s3FileService.validateImageKey(place.getPlaceImg(), placeReqDto.getPlaceImg(), "place"));
        place.setPlaceInfo(placeReqDto.getPlaceInfo());

        return toResDto(place);
    }

    @Override
    public void deletePlace(Long placeId) {
        Place place = placeRepository.findById(placeId).orElseThrow(() -> new PlaceException("장소 삭제 오류"));

        placeRepository.delete(place);
    }

    // 장소 응답 DTO 생성 (사진 키 → 서명 URL)
    private PlaceResDto toResDto(Place place) {
        return new PlaceResDto(place, s3FileService.getUrl(place.getPlaceImg()));
    }
}
