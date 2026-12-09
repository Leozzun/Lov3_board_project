package web.mvc.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import web.mvc.dto.school.SchoolEmailReqDto;
import web.mvc.exception.MemberException;
import web.mvc.service.SchoolVerificationService;
import web.mvc.util.IpRateLimiter;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

// 가입 화면 (로그인 전, 누구나)
// - 안내: 메일 도메인(@ 뒷부분만 받음) → 사용 중인 학교 이름. 학교 목록 전체는 내보내지 않음, IP당 분당 제한
// - 우리 학교 추가 요청: 회원이 없어서 IP당 하루 제한 (서버 메모리)
@RestController
public class SchoolLookupController {

    private final SchoolVerificationService schoolVerificationService;
    private final IpRateLimiter rateLimiter;
    private final IpRateLimiter requestLimiter;

    public SchoolLookupController(SchoolVerificationService schoolVerificationService, Clock clock,
                                  @Value("${school.lookup.per-minute:30}") int perMinute,
                                  @Value("${school.request.ip-daily-limit:5}") int requestDailyLimit) {
        this.schoolVerificationService = schoolVerificationService;
        this.rateLimiter = new IpRateLimiter(perMinute, clock);
        this.requestLimiter = new IpRateLimiter(requestDailyLimit, 24 * 60 * 60_000L, clock);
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

    // 가입 화면 "우리 학교 추가 요청" (등록 안 된 학교 메일로 코드를 받으려 했을 때). 도메인만 기록
    @PostMapping("/schools/requests")
    public ResponseEntity<Map<String, String>> requestSchool(@RequestBody SchoolEmailReqDto dto, HttpServletRequest request) {
        if (!requestLimiter.tryAcquire(request.getRemoteAddr())) {
            throw new MemberException("오늘은 추가 요청을 더 할 수 없어요. 내일 다시 시도해 주세요.", HttpStatus.TOO_MANY_REQUESTS);
        }
        return ResponseEntity.ok(Map.of("message", schoolVerificationService.requestSchool(null, dto.getSchoolEmail())));
    }
}
