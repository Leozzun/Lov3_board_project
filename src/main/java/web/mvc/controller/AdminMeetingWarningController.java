package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.meeting.MatchAccessLogResDto;
import web.mvc.dto.meeting.MeetingWarningAdminResDto;
import web.mvc.dto.meeting.NoShowDetailResDto;
import web.mvc.dto.meeting.NoShowSummaryResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.MeetingWarningAdminService;

import java.util.List;

// 관리자 미팅 경고·노쇼 신고 (U5-4). /admin/** 는 ADMIN만 (SecurityConfig)
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminMeetingWarningController {

    private final MeetingWarningAdminService service;

    @GetMapping("/meeting-warnings")
    public ResponseEntity<List<MeetingWarningAdminResDto>> getWarnings(@RequestParam(required = false) Long memberNo) {
        return ResponseEntity.ok(service.getWarnings(memberNo));
    }

    // 잘못된 경고 취소 → 신청 제한 다시 계산
    @PostMapping("/meeting-warnings/{warningId}/cancel")
    public ResponseEntity<MeetingWarningAdminResDto> cancelWarning(@PathVariable Long warningId) {
        return ResponseEntity.ok(service.cancelWarning(warningId));
    }

    // 노쇼 신고가 들어온 매칭 (숫자만)
    @GetMapping("/meeting-noshow")
    public ResponseEntity<List<NoShowSummaryResDto>> getNoShowMatches() {
        return ResponseEntity.ok(service.getNoShowMatches());
    }

    // 그 매칭 하나 열어 보기 (열 때마다 열람 기록)
    @GetMapping("/meeting-noshow/{matchId}")
    public ResponseEntity<NoShowDetailResDto> openNoShowMatch(@PathVariable Long matchId, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(service.openNoShowMatch(memberDetails.getMember().getMemberNo(), matchId));
    }

    @GetMapping("/meeting-noshow/access-logs")
    public ResponseEntity<List<MatchAccessLogResDto>> getAccessLogs() {
        return ResponseEntity.ok(service.getAccessLogs());
    }
}
