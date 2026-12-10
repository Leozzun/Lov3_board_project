package web.mvc.dev;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

// dev 전용 관리자 도구 (U5-2). /admin/** 라서 관리자만, @Profile("dev")라서 운영에는 주소 자체가 없음(404)
@RestController
@Profile("dev")
@RequestMapping("/admin/dev")
@RequiredArgsConstructor
public class DevToolsController {

    private final DevTestMemberService service;

    public record CreateReq(List<DevTestMemberService.GroupReq> groups) {
    }

    @PostMapping("/test-members")
    public ResponseEntity<List<DevTestMemberService.TestMember>> create(@RequestBody CreateReq req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req.groups()));
    }

    @GetMapping("/test-members")
    public ResponseEntity<List<DevTestMemberService.TestMember>> list() {
        return ResponseEntity.ok(service.list());
    }

    @DeleteMapping("/test-members")
    public ResponseEntity<Map<String, Integer>> deleteAll() {
        return ResponseEntity.ok(Map.of("deleted", service.deleteAll()));
    }

    @PostMapping("/test-members/{memberNo}/token")
    public ResponseEntity<Map<String, Object>> token(@PathVariable Long memberNo) {
        return ResponseEntity.ok(service.token(memberNo));
    }

    @PostMapping("/matches/{matchId}/expire-link")
    public ResponseEntity<Map<String, Boolean>> expireLinkNow(@PathVariable Long matchId) {
        return ResponseEntity.ok(Map.of("expired", service.expireLinkNow(matchId)));
    }

    // U5-4: 모임 시각 당기기 (mode = LATE_CANCEL | REPORT_OPEN | REPORT_CLOSED)
    @PostMapping("/meetings/{meetingId}/shift-time")
    public ResponseEntity<Map<String, Object>> shiftMeetingTime(@PathVariable Long meetingId, @RequestParam String mode) {
        return ResponseEntity.ok(service.shiftMeetingTime(meetingId, mode));
    }

    @GetMapping("/meetings/{meetingId}/applications")
    public ResponseEntity<DevTestMemberService.DevMeetingDetail> meetingDetail(@PathVariable Long meetingId) {
        return ResponseEntity.ok(service.meetingDetail(meetingId));
    }
}
