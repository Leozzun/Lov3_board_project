package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import web.mvc.dto.stats.AdminStatsResDto;
import web.mvc.service.AdminStatsService;

// 관리자 지표 (U8). /admin/** 는 ADMIN만 (SecurityConfig)
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminStatsController {

    private final AdminStatsService adminStatsService;

    @GetMapping("/stats")
    public ResponseEntity<AdminStatsResDto> getStats(@RequestParam(required = false) Long schoolId) {
        return ResponseEntity.ok(adminStatsService.getStats(schoolId));
    }
}
