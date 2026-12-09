package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.report.ReportReqDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.ReportService;

// 신고 (U3-4, 로그인 필요). 글·댓글·사용자, 같은 대상은 1번 (두 번째는 409)
@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @PostMapping
    public ResponseEntity<Void> report(@RequestBody ReportReqDto dto, @AuthenticationPrincipal CustomMemberDetails memberDetails) {
        reportService.report(dto, memberDetails.getMember().getMemberNo());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
