package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.Place;
import web.mvc.dto.place.PlaceGoogleResDto;
import web.mvc.dto.place.PlaceReqDto;
import web.mvc.dto.place.PlaceResDto;
import web.mvc.exception.FileException;
import web.mvc.exception.PlaceException;
import web.mvc.place.google.GoogleApi;
import web.mvc.place.google.GoogleMapsLinks;
import web.mvc.place.google.GooglePlaceDetailsClient;
import web.mvc.place.google.GooglePlacesUsageLimiter;
import web.mvc.repository.PlaceRepository;
import web.mvc.repository.RegionRepository;
import web.mvc.service.PlaceService;
import web.mvc.service.S3FileService;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PlaceServiceImpl implements PlaceService {

    private final PlaceRepository placeRepository;
    private final S3FileService s3FileService;
    private final ImageReferenceChecker imageReferenceChecker;
    private final RegionRepository regionRepository;
    private final GooglePlaceDetailsClient detailsClient;
    private final GooglePlacesUsageLimiter googleLimiter;


    @Override
    @Transactional(readOnly = true)
    public List<PlaceResDto> getPlaces(String keyword, List<Long> regionIds, String category) {
        String kw = keyword == null || keyword.isBlank() ? null : keyword.strip();
        boolean anyRegion = regionIds == null || regionIds.isEmpty();
        String cat = category == null || category.isBlank() ? null : category;
        return placeRepository.findForList(kw, anyRegion, anyRegion ? List.of(-1L) : regionIds, cat)
                .stream().map(this::toResDto).toList();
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
        applyRegionAndCategory(place, placeReqDto);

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
        applyRegionAndCategory(place, placeReqDto);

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

    /**
     * 장소 상세 Google 정보
     * - 순서: 회원별 상한 → 전체 한도 → Details 호출 (회원별 상한에 걸리면 전체 한도는 깎지 않음)
     * - 트랜잭션 밖에서 (Google을 기다리는 동안 DB 연결을 잡지 않음). 받은 주소·좌표는 응답에만, 저장·로그 없음
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public PlaceGoogleResDto getGoogleInfo(Long placeId, Long memberNo) {
        Place place = placeRepository.findById(placeId).orElseThrow(() -> new PlaceException("장소를 찾을 수 없어요.", HttpStatus.NOT_FOUND));
        if (place.getGooglePlaceId() == null) {
            throw new PlaceException("Google 장소가 아니에요.");
        }
        String mapsUrl = GoogleMapsLinks.place(place.getPlaceName(), place.getGooglePlaceId());
        if (!detailsClient.isConfigured()) {
            return PlaceGoogleResDto.unavailable(PlaceGoogleResDto.NOT_CONFIGURED, mapsUrl);
        }
        if (!googleLimiter.tryAcquireDetailsForMember(memberNo)) {
            return PlaceGoogleResDto.unavailable(PlaceGoogleResDto.MEMBER_LIMIT, mapsUrl);
        }
        if (!googleLimiter.tryAcquire(GoogleApi.GOOGLE_DETAILS)) {
            return PlaceGoogleResDto.unavailable(PlaceGoogleResDto.DAILY_LIMIT, mapsUrl);
        }
        try {
            return detailsClient.get(place.getGooglePlaceId())
                    .map(d -> PlaceGoogleResDto.of(d.address(), d.lat(), d.lng(), mapsUrl))
                    .orElseGet(() -> PlaceGoogleResDto.unavailable(PlaceGoogleResDto.NOT_FOUND, mapsUrl));
        } catch (RuntimeException e) {
            log.warn("Google 장소 상세 조회 실패: placeId={}, {}", placeId, e.getClass().getSimpleName());
            return PlaceGoogleResDto.unavailable(PlaceGoogleResDto.FAILED, mapsUrl);
        }
    }

    // 지역·카테고리 (관리자 직접 등록·수정). 둘 다 선택, 값이 있으면 검사
    private void applyRegionAndCategory(Place place, PlaceReqDto dto) {
        if (dto.getPlaceCategory() != null && !dto.getPlaceCategory().isBlank() && !Place.CATEGORIES.contains(dto.getPlaceCategory())) {
            throw new PlaceException("카테고리가 올바르지 않아요.");
        }
        place.setPlaceCategory(dto.getPlaceCategory() == null || dto.getPlaceCategory().isBlank() ? null : dto.getPlaceCategory());
        place.setRegion(dto.getRegionId() == null ? null
                : regionRepository.findById(dto.getRegionId()).orElseThrow(() -> new PlaceException("지역이 올바르지 않아요.")));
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
