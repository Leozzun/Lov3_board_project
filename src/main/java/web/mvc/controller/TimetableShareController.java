package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.timetable.ShareSettingReqDto;
import web.mvc.dto.timetable.ShareStatusResDto;
import web.mvc.exception.TimetableException;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.TimetableShareService;

// 시간표 공유 (SPEC 7-6, 로그인 필요). 공유는 선택이고 회원 스위치 하나로 이번 학기 이후 전부
@RestController
@RequestMapping("/timetables/share")
@RequiredArgsConstructor
public class TimetableShareController {

    private final TimetableShareService timetableShareService;

    @GetMapping
    public ResponseEntity<ShareStatusResDto> getStatus(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableShareService.getStatus(memberDetails.getMember().getMemberNo()));
    }

    // shared=true는 화면에서 안내를 보고 "공유하기"를 누른 것 = 동의
    @PutMapping
    public ResponseEntity<ShareStatusResDto> setShared(@RequestBody ShareSettingReqDto dto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        if (dto.getShared() == null) throw new TimetableException("공유할지 골라 주세요.");
        return ResponseEntity.ok(timetableShareService.setShared(memberDetails.getMember().getMemberNo(), dto.getShared()));
    }
}
