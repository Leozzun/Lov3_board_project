package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import web.mvc.dto.home.HomeResDto;
import web.mvc.security.CustomMemberDetails;
import web.mvc.service.HomeService;

// 홈 (U6): 로그인 회원 홈 화면 데이터 한 번에 (비로그인 401, 학교 인증 전 계정은 JWTFilter가 403)
// ?schoolId는 관리자만 씀(볼 학교). 회원이 보내면 서비스에서 무시
@RestController
@RequiredArgsConstructor
public class HomeController {

    private final HomeService homeService;

    @GetMapping("/home")
    public ResponseEntity<HomeResDto> getHome(@AuthenticationPrincipal CustomMemberDetails memberDetails,
                                              @RequestParam(required = false) Long schoolId) {
        return ResponseEntity.ok(homeService.getHome(memberDetails.getMember().getMemberNo(), schoolId));
    }
}
