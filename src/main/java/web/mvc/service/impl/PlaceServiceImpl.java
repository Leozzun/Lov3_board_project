package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Place;
import web.mvc.dto.place.PlaceReqDto;
import web.mvc.dto.place.PlaceResDto;
import web.mvc.exception.FileException;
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
    private final ImageReferenceChecker imageReferenceChecker;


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
    public PlaceResDto addPlace(PlaceReqDto placeReqDto, Long adminNo) {

        Place place = new Place();
        place.setPlaceName(placeReqDto.getPlaceName());
        place.setPlaceImg(resolveImage(null, placeReqDto.getPlaceImg(), adminNo));
        place.setPlaceInfo(placeReqDto.getPlaceInfo());

        Place saved = placeRepository.save(place);

        return toResDto(saved);
    }

    @Override
    public PlaceResDto updatePlace(PlaceReqDto placeReqDto, Long placeId, Long adminNo) {

        Place place = placeRepository.findById(placeId).orElseThrow(() -> new PlaceException("장소 수정 오류"));
        String oldImage = place.getPlaceImg();
        place.setPlaceName(placeReqDto.getPlaceName());
        place.setPlaceImg(resolveImage(oldImage, placeReqDto.getPlaceImg(), adminNo));
        place.setPlaceInfo(placeReqDto.getPlaceInfo());

        // 사진이 바뀌었으면 예전 사진은 커밋 후 삭제 (DB 반영 후 판단해야 이 장소가 쓰는 것으로 잡히지 않음)
        if (oldImage != null && !oldImage.equals(place.getPlaceImg())) {
            placeRepository.flush();
            if (imageReferenceChecker.canDeletePlaceImage(oldImage)) {
                s3FileService.deleteAfterCommit(oldImage);
            }
        }

        return toResDto(place);
    }

    @Override
    public void deletePlace(Long placeId) {
        Place place = placeRepository.findById(placeId).orElseThrow(() -> new PlaceException("장소 삭제 오류"));
        String image = place.getPlaceImg();

        placeRepository.delete(place);

        if (image != null) {
            placeRepository.flush();
            if (imageReferenceChecker.canDeletePlaceImage(image)) {
                s3FileService.deleteAfterCommit(image);
            }
        }
    }

    // 장소 사진 키 결정
    // - 빈 값: 사진 없음 / 지금 값 그대로: 유지
    // - 이 관리자가 올린 임시 키(tmp/{관리자번호}/...): place/{UUID}.jpg로 복사, 임시 원본은 커밋 후 삭제
    // - 그 외(다른 사람의 임시 키, 임의 경로): 400
    private String resolveImage(String currentKey, String requestedKey, Long adminNo) {
        if (requestedKey == null || requestedKey.isBlank()) {
            return null;
        }
        if (requestedKey.equals(currentKey)) {
            return currentKey;
        }
        if (!s3FileService.isOwnTempKey(requestedKey, adminNo)) {
            throw new FileException("올릴 수 없는 사진이에요.");
        }
        String finalKey = s3FileService.copyToFinal(requestedKey, "place");
        s3FileService.deleteAfterCommit(requestedKey);
        return finalKey;
    }

    // 장소 응답 DTO 생성 (사진 키 → 서명 URL)
    private PlaceResDto toResDto(Place place) {
        return new PlaceResDto(place, s3FileService.getUrl(place.getPlaceImg()));
    }
}
