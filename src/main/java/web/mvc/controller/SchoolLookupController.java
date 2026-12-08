package web.mvc.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import web.mvc.exception.MemberException;
import web.mvc.service.SchoolVerificationService;
import web.mvc.util.IpRateLimiter;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

// 가입 화면 안내: 메일 도메인(@ 뒷부분만 받음) → 사용 중인 학교 이름. 누구나, 학교 목록 전체는 내보내지 않음, IP당 분당 제한
@RestController
public class SchoolLookupController {

    private final SchoolVerificationService schoolVerificationService;
    private final IpRateLimiter rateLimiter;

    public SchoolLookupController(SchoolVerificationService schoolVerificationService, Clock clock,
                                  @Value("${school.lookup.per-minute:30}") int perMinute) {
        this.schoolVerificationService = schoolVerificationService;
        this.rateLimiter = new IpRateLimiter(perMinute, clock);
    }

    @GetMapping("/schools/lookup")
    public ResponseEntity<Map<String, String>> lookup(@RequestParam String domain, HttpServletRequest request) {
        if (!rateLimiter.tryAcquire(request.getRemoteAddr())) {
            throw new MemberException("잠시 후 다시 시도해 주세요.", HttpStatus.TOO_MANY_REQUESTS);
        }
        Map<String, String> body = new HashMap<>();
        body.put("schoolName", schoolVerificationService.lookupSchoolName(domain));    // 없으면 null
        return ResponseEntity.ok(body);
    }
}
