package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.place.PlaceGoogleResDto;
import web.mvc.dto.place.PlaceReqDto;
import web.mvc.dto.place.PlaceResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.PlaceService;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/places")
public class PlaceController {

    private final PlaceService placeService;

    // 장소 탭 목록: ?regionIds=1,4&category=CAFE (둘 다 선택, 지역이 없으면 전체), 최근 등록순
    @GetMapping
    public ResponseEntity<List<PlaceResDto>> getPlaces(@RequestParam(required = false) List<Long> regionIds,
                                                       @RequestParam(required = false) String category) {
        return ResponseEntity.ok(placeService.getPlaces(null, regionIds, category));
    }

    @GetMapping("/search")
    public ResponseEntity<List<PlaceResDto>> searchPlaces(@RequestParam String keyword,
                                                          @RequestParam(required = false) List<Long> regionIds,
                                                          @RequestParam(required = false) String category) {

        List<PlaceResDto> result = placeService.getPlaces(keyword, regionIds, category);

        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    // 장소 상세의 Google 정보 (로그인 회원만, 하루 한도 전체 + 회원별). 못 가져오면 200 + available=false
    @GetMapping("/{placeId}/google")
    public ResponseEntity<PlaceGoogleResDto> getPlaceGoogleInfo(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long placeId) {
        return ResponseEntity.ok(placeService.getGoogleInfo(placeId, memberDetails.getMember().getMemberNo()));
    }

    @GetMapping("/{placeId}")
    public ResponseEntity<PlaceResDto> getPlace(@PathVariable Long placeId) {

        PlaceResDto result = placeService.getPlace(placeId);

        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    @PostMapping
    public ResponseEntity<PlaceResDto> addPlace(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody PlaceReqDto placeReqDto) {

        PlaceResDto result = placeService.addPlace(placeReqDto, memberDetails.getMember().getMemberNo());

        return ResponseEntity.status(HttpStatus.CREATED).body(result) ;
    }

    @PutMapping("/{placeId}")
    public ResponseEntity<PlaceResDto> updatePlace(@AuthenticationPrincipal CustomMemberDetails memberDetails, @PathVariable Long placeId, @RequestBody PlaceReqDto placeReqDto) {

        PlaceResDto result = placeService.updatePlace(placeReqDto, placeId, memberDetails.getMember().getMemberNo());

        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    @DeleteMapping("/{placeId}")
    public ResponseEntity<Void> deletePlace(@PathVariable Long placeId) {

        placeService.deletePlace(placeId);

        return ResponseEntity.noContent().build();
    }
}
