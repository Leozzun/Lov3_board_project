package web.mvc.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import web.mvc.dto.school.MySchoolResDto;
import web.mvc.dto.school.SchoolEmailReqDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.dto.school.SchoolDepartmentListResDto;
import web.mvc.service.EmailVerificationService;
import web.mvc.service.SchoolDepartmentService;
import web.mvc.service.SchoolVerificationService;

import java.util.Map;

// 학교 인증 (UNIV3 U2). 로그인 필요 (SecurityConfig의 anyRequest().authenticated())
@RestController
@RequestMapping("/members/my/school")
@RequiredArgsConstructor
public class SchoolVerificationController {

    private final SchoolVerificationService schoolVerificationService;
    private final SchoolDepartmentService schoolDepartmentService;

    @GetMapping
    public ResponseEntity<MySchoolResDto> getMySchool(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(schoolVerificationService.getMySchool(memberDetails.getMember().getMemberNo()));
    }

    // 내 학교 학과 목록 (U4-7, 학과 입력칸 드롭다운). 숨긴 학과 제외, 회원 정보 없음
    @GetMapping("/departments")
    public ResponseEntity<SchoolDepartmentListResDto> getMyDepartments(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(schoolDepartmentService.getMyDepartments(memberDetails.getMember().getMemberNo()));
    }

    // 학교 메일로 코드 받기. 운영에서는 request.getRemoteAddr()가 X-Forwarded-For로 찾은 진짜 사용자 IP
    @PostMapping("/code")
    public ResponseEntity<Map<String, Object>> sendCode(@AuthenticationPrincipal CustomMemberDetails memberDetails,
                                                        @RequestBody SchoolEmailReqDto dto, HttpServletRequest request) {
        String schoolName = schoolVerificationService.sendCode(memberDetails.getMember().getMemberNo(), dto.getSchoolEmail(), request.getRemoteAddr());
        Map<String, Object> body = new java.util.HashMap<>(EmailVerificationService.sentResponse(schoolName + " 메일로 인증 코드를 보냈어요."));
        body.put("schoolName", schoolName);
        return ResponseEntity.ok(body);
    }

    @PostMapping("/verify")
    public ResponseEntity<MySchoolResDto> verify(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody SchoolEmailReqDto dto) {
        return ResponseEntity.ok(schoolVerificationService.verify(memberDetails.getMember().getMemberNo(), dto.getSchoolEmail(), dto.getCode()));
    }

    // 우리 학교 추가 요청 (지원 안 하는 학교 메일일 때). 도메인만 기록
    @PostMapping("/requests")
    public ResponseEntity<Map<String, String>> requestSchool(@AuthenticationPrincipal CustomMemberDetails memberDetails, @RequestBody SchoolEmailReqDto dto) {
        return ResponseEntity.ok(Map.of("message", schoolVerificationService.requestSchool(memberDetails.getMember().getMemberNo(), dto.getSchoolEmail())));
    }

    // 가입 이메일이 학교 메일이면 코드 없이 한 번에
    @PostMapping("/signup-email")
    public ResponseEntity<MySchoolResDto> verifyWithSignupEmail(@AuthenticationPrincipal CustomMemberDetails memberDetails) {
        return ResponseEntity.ok(schoolVerificationService.verifyWithSignupEmail(memberDetails.getMember().getMemberNo()));
    }
}
