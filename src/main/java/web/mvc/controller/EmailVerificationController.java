package web.mvc.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import web.mvc.dto.emailVerification.EmailVerificationReqDto;
import web.mvc.service.EmailVerificationService;
import web.mvc.service.MemberService;

import java.util.Map;

// 가입 전 이메일 인증 (로그인 불필요)
@RestController
@RequiredArgsConstructor
@RequestMapping("/members/email-verifications")
public class EmailVerificationController {

    private final EmailVerificationService emailVerificationService;
    private final MemberService memberService;

    // 인증 코드 발송 (학교 메일로만 가입, 이미 가입된 메일은 거절). 운영에서는 request.getRemoteAddr()가 X-Forwarded-For로 찾은 진짜 사용자 IP
    @PostMapping
    public ResponseEntity<Map<String, Object>> sendCode(@RequestBody EmailVerificationReqDto dto, HttpServletRequest request) {

        memberService.sendSignupCode(dto.getEmail(), request.getRemoteAddr());

        return ResponseEntity.ok(EmailVerificationService.sentResponse("인증 코드를 보냈어요."));
    }

    // 인증 코드 확인 → 일회용 가입 토큰 발급 (가입 요청에 이메일과 함께 보냄, 30분 유효)
    @PostMapping("/verify")
    public ResponseEntity<Map<String, String>> verifyCode(@RequestBody EmailVerificationReqDto dto) {

        String signupToken = emailVerificationService.verifyCode(dto.getEmail(), dto.getCode());

        return ResponseEntity.ok(Map.of("message", "이메일 인증이 완료됐어요.", "signupToken", signupToken));
    }
}
