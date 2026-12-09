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
import web.mvc.service.MeetingService;

import java.util.List;

// 미팅 (U5, SPEC 9). U5-1: 모집 중 목록 + 서버 시각 / U5-2: 신청·취소·신청 인원·내 신청(진행 단계)·매칭 결과·차단
@RestController
@RequiredArgsConstructor
public class MeetingController {

    private final MeetingService meetingService;

    @GetMapping("/meetings")
    public ResponseEntity<MeetingListResDto> getMeetings(@RequestParam(required = false) String kind,
                                                         @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(meetingService.getOpenMeetings(no(memberDetails), kind));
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

    private static Long no(CustomMemberDetails d) {
        return d.getMember().getMemberNo();
    }
}
