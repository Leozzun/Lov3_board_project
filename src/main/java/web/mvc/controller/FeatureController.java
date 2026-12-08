package web.mvc.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import web.mvc.config.FeatureFlags;

import java.util.Map;

// 화면이 켜고 꺼진 기능을 알 수 있게 (누구나, 값만). 예: 본인확인이 꺼져 있으면 마이페이지 카드·관리자 탭 숨김
@RestController
@RequiredArgsConstructor
public class FeatureController {

    private final FeatureFlags featureFlags;

    @GetMapping("/features")
    public ResponseEntity<Map<String, Boolean>> getFeatures() {
        return ResponseEntity.ok(Map.of("identityVerification", featureFlags.identityVerification()));
    }
}
