package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.timetable.ImportReqDto;
import web.mvc.dto.timetable.ImportResDto;
import web.mvc.dto.timetable.SharedListResDto;
import web.mvc.dto.timetable.SharedPreviewResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.TimetableSharedService;

// 공유된 시간표 목록·미리보기·가져오기·신고 (SPEC 7-6, 로그인 필요). 같은 학교·학과·학기만, key는 시간표 내용으로 만든 값
@RestController
@RequestMapping("/timetables/{year}/{term}/shared")
@RequiredArgsConstructor
public class TimetableSharedController {

    private final TimetableSharedService timetableSharedService;

    @GetMapping
    public ResponseEntity<SharedListResDto> getList(@PathVariable int year, @PathVariable String term,
                                                    @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableSharedService.getList(memberDetails.getMember().getMemberNo(), year, term));
    }

    @GetMapping("/{key}")
    public ResponseEntity<SharedPreviewResDto> getPreview(@PathVariable int year, @PathVariable String term, @PathVariable String key,
                                                          @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableSharedService.getPreview(memberDetails.getMember().getMemberNo(), year, term, key));
    }

    @PostMapping("/{key}/import")
    public ResponseEntity<ImportResDto> importTo(@PathVariable int year, @PathVariable String term, @PathVariable String key,
                                                 @RequestBody ImportReqDto dto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(timetableSharedService.importTo(memberDetails.getMember().getMemberNo(), year, term, key, dto));
    }

    @PostMapping("/{key}/report")
    public ResponseEntity<Void> report(@PathVariable int year, @PathVariable String term, @PathVariable String key,
                                       @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        timetableSharedService.report(memberDetails.getMember().getMemberNo(), year, term, key);
        return ResponseEntity.noContent().build();
    }
}
