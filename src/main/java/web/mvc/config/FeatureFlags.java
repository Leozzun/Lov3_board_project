package web.mvc.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import web.mvc.exception.FeatureDisabledException;

/**
 * 기능 켜고 끄기 (설정값)
 * - feature.identity-verification: 본인확인(포즈 셀카)·사진 변경 확인. 기본 false (2026-12-09 UNIV3 U2에서 끔, 배지는 학교 인증 배지로)
 *   끄면: 관련 API 404, 매일 4시 만료 작업 없음(IdentityVerificationScheduler), 대표 사진을 바꿔도 확인 대기열 안 생김
 *   코드·테이블(identity_verification, member.verified_*)·S3 수명 주기 규칙은 그대로 → 다시 켜려면 설정값만 true
 */
@Component
public class FeatureFlags {

    public static final String IDENTITY_VERIFICATION = "feature.identity-verification";

    private final boolean identityVerification;

    public FeatureFlags(@Value("${" + IDENTITY_VERIFICATION + ":false}") boolean identityVerification) {
        this.identityVerification = identityVerification;
    }

    public boolean identityVerification() {
        return identityVerification;
    }

    // 꺼져 있으면 없는 주소처럼 404
    public void requireIdentityVerification() {
        if (!identityVerification) {
            throw new FeatureDisabledException();
        }
    }
}
