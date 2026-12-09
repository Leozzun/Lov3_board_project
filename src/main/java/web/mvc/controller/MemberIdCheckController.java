package web.mvc.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import web.mvc.exception.MemberException;
import web.mvc.service.MemberService;
import web.mvc.util.IpRateLimiter;

import java.time.Clock;

// 가입 화면 아이디 사용 가능 여부 (로그인 전, 누구나). 입력 중에 부르므로 IP당 분당 제한 (서버 메모리)
// true = 쓸 수 있음. 형식이 틀리거나(영문 소문자·숫자·밑줄 4~20자) 이미 있거나 예약된 아이디면 false
@RestController
public class MemberIdCheckController {

    private final MemberService memberService;
    private final IpRateLimiter rateLimiter;

    public MemberIdCheckController(MemberService memberService, Clock clock,
                                   @Value("${member.check-id.per-minute:30}") int perMinute) {
        this.memberService = memberService;
        this.rateLimiter = new IpRateLimiter(perMinute, clock);
    }

    @GetMapping("/members/check")
    public ResponseEntity<Boolean> checkDuplicateId(@RequestParam String id, HttpServletRequest request) {
        if (!rateLimiter.tryAcquire(request.getRemoteAddr())) {
            throw new MemberException("잠시 후 다시 시도해 주세요.", HttpStatus.TOO_MANY_REQUESTS);
        }
        return ResponseEntity.ok(memberService.checkDuplicateId(id));
    }
}
