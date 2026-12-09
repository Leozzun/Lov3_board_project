package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.meeting.MeetingListResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.MeetingService;

// 미팅 (U5, SPEC 9). U5-1: 우리 학교 모집 중 모임 목록 (학교 인증 회원) + 서버 현재 시각
@RestController
@RequestMapping("/meetings")
@RequiredArgsConstructor
public class MeetingController {

    private final MeetingService meetingService;

    @GetMapping
    public ResponseEntity<MeetingListResDto> getMeetings(@RequestParam(required = false) String kind,
                                                           @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(meetingService.getOpenMeetings(memberDetails.getMember().getMemberNo(), kind));
    }
}
