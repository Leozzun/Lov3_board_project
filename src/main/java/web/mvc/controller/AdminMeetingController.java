package web.mvc.controller;

import web.mvc.exception.MeetingException;
import web.mvc.dto.meeting.CafeHitResDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.meeting.MeetingAdminResDto;
import web.mvc.dto.meeting.MeetingAdminStatsResDto;
import web.mvc.dto.meeting.MeetingReqDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.MeetingAdminService;

import java.util.List;
import java.util.Map;

// 관리자 미팅 모임 (U5-1): 초안 수정·승인·취소, 학팅 등록, 초안 바로 만들기. /admin/** 는 관리자만 (SecurityConfig)
@RestController
@RequestMapping("/admin/meetings")
@RequiredArgsConstructor
public class AdminMeetingController {

    private final MeetingAdminService meetingAdminService;

    @GetMapping
    public ResponseEntity<List<MeetingAdminResDto>> getMeetings(@RequestParam(required = false) String status,
                                                                @RequestParam(defaultValue = "false") boolean hidden) {
        return ResponseEntity.ok(meetingAdminService.getMeetings(status, hidden));
    }

    @PostMapping
    public ResponseEntity<MeetingAdminResDto> create(@RequestBody MeetingReqDto dto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.status(HttpStatus.CREATED).body(meetingAdminService.create(memberDetails.getMember().getMemberNo(), dto));
    }

    @PutMapping("/{meetingId}")
    public ResponseEntity<MeetingAdminResDto> update(@PathVariable Long meetingId, @RequestBody MeetingReqDto dto) {
        return ResponseEntity.ok(meetingAdminService.update(meetingId, dto));
    }

    @PostMapping("/{meetingId}/open")
    public ResponseEntity<MeetingAdminResDto> open(@PathVariable Long meetingId) {
        return ResponseEntity.ok(meetingAdminService.open(meetingId));
    }

    @PostMapping("/{meetingId}/cancel")
    public ResponseEntity<MeetingAdminResDto> cancel(@PathVariable Long meetingId) {
        return ResponseEntity.ok(meetingAdminService.cancel(meetingId));
    }

    // 목록에서 숨기기 / 다시 보이기 (취소 모임만, V40)
    @PostMapping("/{meetingId}/hide")
    public ResponseEntity<MeetingAdminResDto> hide(@PathVariable Long meetingId) {
        return ResponseEntity.ok(meetingAdminService.setHidden(meetingId, true));
    }

    @PostMapping("/{meetingId}/unhide")
    public ResponseEntity<MeetingAdminResDto> unhide(@PathVariable Long meetingId) {
        return ResponseEntity.ok(meetingAdminService.setHidden(meetingId, false));
    }

    // 취소 모임 삭제 (매칭 없던 것만, 신청·추천 카페·학교 연결 함께). 매칭이 있었으면 409 → 숨기기
    @DeleteMapping("/{meetingId}")
    public ResponseEntity<Void> delete(@PathVariable Long meetingId) {
        meetingAdminService.delete(meetingId);
        return ResponseEntity.noContent().build();
    }

    // 신청 현황 숫자만 (운영도). 개인 신청자 목록은 dev 전용(/admin/dev/...)이고, 운영에서는 신고 처리 때 그 매칭만 열람(U5-4)
    // 추천 카페 (place_id 목록) / 다시 찾기 (U5-3)
    @GetMapping("/{meetingId}/cafes")
    public ResponseEntity<List<String>> getCafes(@PathVariable Long meetingId) {
        return ResponseEntity.ok(meetingAdminService.getCafes(meetingId));
    }

    @PostMapping("/{meetingId}/cafes")
    public ResponseEntity<Map<String, Integer>> refreshCafes(@PathVariable Long meetingId) {
        return ResponseEntity.ok(Map.of("count", meetingAdminService.refreshCafes(meetingId)));
    }

    // 학교 위치 고르기: 학교 이름으로 Google 검색 → 후보(이름·주소·place_id). 고른 place_id만 학교 관리 PATCH로 저장
    @GetMapping("/school-places")
    public ResponseEntity<List<CafeHitResDto>> searchSchoolPlaces(@RequestParam String q) {
        return meetingAdminService.searchSchoolPlaces(q).map(ResponseEntity::ok)
                .orElseThrow(() -> new MeetingException("지금은 Google 검색을 쓸 수 없어요. (오늘 한도 또는 연결 문제)", HttpStatus.SERVICE_UNAVAILABLE));
    }

    @GetMapping("/{meetingId}/stats")
    public ResponseEntity<MeetingAdminStatsResDto> getStats(@PathVariable Long meetingId) {
        return ResponseEntity.ok(meetingAdminService.getStats(meetingId));
    }

    // 다음 주 과팅 초안을 지금 만들기 (월요일 09:00 자동 생성과 같음, 이미 있으면 건너뜀)
    @PostMapping("/drafts")
    public ResponseEntity<Map<String, Integer>> createDrafts() {
        return ResponseEntity.ok(Map.of("created", meetingAdminService.createWeeklyDrafts()));
    }
}
