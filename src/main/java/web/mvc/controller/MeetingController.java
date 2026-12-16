package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.meeting.ApplyResDto;
import web.mvc.dto.meeting.BlockReqDto;
import web.mvc.dto.meeting.BlockResDto;
import web.mvc.dto.meeting.MatchResDto;
import web.mvc.dto.meeting.MeetingListResDto;
import web.mvc.dto.meeting.MeetingStatsResDto;
import web.mvc.dto.meeting.MyMeetingResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.dto.meeting.CafeChoiceReqDto;
import web.mvc.dto.meeting.LeaveResDto;
import web.mvc.dto.meeting.NoShowReqDto;
import web.mvc.dto.meeting.CafeHitResDto;
import web.mvc.dto.meeting.CafePhotoResDto;
import web.mvc.dto.meeting.CafeResDto;
import web.mvc.dto.meeting.OpenChatReqDto;
import web.mvc.exception.MeetingException;
import web.mvc.service.MeetingMatchService;
import web.mvc.service.MeetingService;

import java.util.List;

// 미팅 (U5, SPEC 9). U5-1: 모집 중 목록 + 서버 시각 / U5-2: 신청·취소·신청 인원·내 신청(진행 단계)·매칭 결과·차단
@RestController
@RequiredArgsConstructor
public class MeetingController {

    private final MeetingService meetingService;
    private final MeetingMatchService matchService;

    @GetMapping("/meetings")
    public ResponseEntity<MeetingListResDto> getMeetings(@RequestParam(required = false) String kind,
                                                         @RequestParam(required = false) Long schoolId,
                                                         @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(meetingService.getOpenMeetings(no(memberDetails), kind, schoolId));   // schoolId는 관리자 "볼 학교"만
    }

    // 신청 (생년월일은 PUT /members/my/birth-date, 학과는 PUT /members/my로 먼저). 응답에 매칭 여부와 시간표 안내
    @PostMapping("/meetings/{meetingId}/applications")
    public ResponseEntity<ApplyResDto> apply(@PathVariable Long meetingId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.status(HttpStatus.CREATED).body(meetingService.apply(no(memberDetails), meetingId));
    }

    // 짝 생기기 전 취소
    @DeleteMapping("/meetings/applications/{applicationId}")
    public ResponseEntity<Void> cancel(@PathVariable Long applicationId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        meetingService.cancel(no(memberDetails), applicationId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/meetings/{meetingId}/stats")
    public ResponseEntity<MeetingStatsResDto> getStats(@PathVariable Long meetingId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(meetingService.getStats(no(memberDetails), meetingId));
    }

    @GetMapping("/meetings/my")
    public ResponseEntity<List<MyMeetingResDto>> getMine(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(meetingService.getMine(no(memberDetails)));
    }

    @GetMapping("/meetings/matches/{matchId}")
    public ResponseEntity<MatchResDto> getMatch(@PathVariable Long matchId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(meetingService.getMatch(no(memberDetails), matchId));
    }

    @GetMapping("/blocks")
    public ResponseEntity<List<BlockResDto>> getBlocks(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(meetingService.getBlocks(no(memberDetails)));
    }

    @PostMapping("/blocks")
    public ResponseEntity<Void> block(@RequestBody BlockReqDto dto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        meetingService.block(no(memberDetails), dto.getMemberNo());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/blocks/{memberNo}")
    public ResponseEntity<Void> unblock(@PathVariable Long memberNo, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        meetingService.unblock(no(memberDetails), memberNo);
        return ResponseEntity.noContent().build();
    }

    // ---------- 매칭 뒤 (U5-3): 대표 안내 확인, 오픈채팅 링크, 카페 ----------

    @PostMapping("/meetings/matches/{matchId}/leader-ack")
    public ResponseEntity<Void> ackLeader(@PathVariable Long matchId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        matchService.ackLeader(no(memberDetails), matchId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/meetings/matches/{matchId}/open-chat")
    public ResponseEntity<Void> postOpenChat(@PathVariable Long matchId, @RequestBody OpenChatReqDto req,
                                             @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        matchService.postOpenChat(no(memberDetails), matchId, req.openChatUrl());
        return ResponseEntity.noContent().build();
    }

    // 매칭 후 취소 (U5-4): 미팅 전까지. 24시간 안이면 경고 1회 → {"warned": true}
    @PostMapping("/meetings/matches/{matchId}/leave")
    public ResponseEntity<LeaveResDto> leave(@PathVariable Long matchId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(matchService.leave(no(memberDetails), matchId));
    }

    // 노쇼 신고 (U5-4): 같은 매칭 사람만, 미팅 시각부터 24시간 안. 누가 신고했는지는 상대에게 알리지 않음
    @PostMapping("/meetings/matches/{matchId}/noshow")
    public ResponseEntity<Void> reportNoShow(@PathVariable Long matchId, @RequestBody NoShowReqDto req,
                                             @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        matchService.reportNoShow(no(memberDetails), matchId, req.targetMemberNo());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/meetings/matches/{matchId}/cafe")
    public ResponseEntity<Void> chooseCafe(@PathVariable Long matchId, @RequestBody CafeChoiceReqDto req,
                                           @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        matchService.chooseCafe(no(memberDetails), matchId, req.placeId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/meetings/matches/{matchId}/cafes/search")
    public ResponseEntity<List<CafeHitResDto>> searchCafes(@PathVariable Long matchId, @RequestParam String q,
                                                           @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return matchService.searchCafes(no(memberDetails), matchId, q).map(ResponseEntity::ok)
                .orElseThrow(() -> new MeetingException("지금은 카페 검색을 쓸 수 없어요. 추천 카페에서 골라 주세요. (오늘 검색 한도 또는 연결 문제)", HttpStatus.SERVICE_UNAVAILABLE));
    }

    @GetMapping("/meetings/matches/{matchId}/cafes/{placeId}")
    public ResponseEntity<CafeResDto> cafeInfo(@PathVariable Long matchId, @PathVariable String placeId,
                                               @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(matchService.cafeInfo(no(memberDetails), matchId, placeId));
    }

    // 사진이 없거나 한도 초과·실패면 204 → 화면은 기본 그림
    @GetMapping("/meetings/matches/{matchId}/cafes/{placeId}/photo")
    public ResponseEntity<CafePhotoResDto> cafePhoto(@PathVariable Long matchId, @PathVariable String placeId,
                                                     @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return matchService.cafePhoto(no(memberDetails), matchId, placeId).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    private static Long no(CustomMemberDetails d) {
        return d.getMember().getMemberNo();
    }
}
