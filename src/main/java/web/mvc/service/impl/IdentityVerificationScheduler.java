package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import web.mvc.service.IdentityVerificationService;

// 본인확인 만료 처리: 매일 새벽 4시 (포즈 30분 초과 신청, 7일 동안 검수 안 된 셀카 삭제)
@Slf4j
@Component
@RequiredArgsConstructor
public class IdentityVerificationScheduler {

    private final IdentityVerificationService identityVerificationService;

    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
    public void expireStale() {
        int count = identityVerificationService.expireStale();
        log.info("본인확인 만료 처리 {}건", count);
    }
}
