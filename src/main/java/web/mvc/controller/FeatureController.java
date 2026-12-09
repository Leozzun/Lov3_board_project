package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.core.env.Environment;
import web.mvc.config.FeatureFlags;
import web.mvc.dev.DevToolsGuard;

import java.util.Map;

// 화면이 켜고 꺼진 기능을 알 수 있게 (누구나, 값만). 예: 본인확인이 꺼져 있으면 프로필 탭 카드·관리자 탭 숨김
@RestController
@RequiredArgsConstructor
public class FeatureController {

    private final FeatureFlags featureFlags;
    private final Environment environment;

    @GetMapping("/features")
    public ResponseEntity<Map<String, Boolean>> getFeatures() {
        // devTools: dev 프로필에서만 true (관리자 화면의 테스트 계정·신청 목록 버튼, U5-2)
        return ResponseEntity.ok(Map.of("identityVerification", featureFlags.identityVerification(), "devTools", DevToolsGuard.enabled(environment)));
    }
}
