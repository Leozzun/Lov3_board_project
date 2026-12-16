package web.mvc.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import web.mvc.service.StatSnapshotService;

// 관리자 지표 집계 (U8): 매일 04:10, 보관 기간 정리(04:30)가 원본을 지우기 전에
// 서버가 켜질 때 어제 집계가 없으면 바로 채움 (배포 후 첫 실행, 04:10에 꺼져 있던 날). 로그는 칸 수만
@Slf4j
@Component
public class StatSnapshotScheduler {

    private final StatSnapshotService statSnapshotService;
    private final boolean catchUpOnStart;

    public StatSnapshotScheduler(StatSnapshotService statSnapshotService, @Value("${stats.catch-up-on-start:true}") boolean catchUpOnStart) {
        this.statSnapshotService = statSnapshotService;
        this.catchUpOnStart = catchUpOnStart;
    }

    @Scheduled(cron = "0 10 4 * * *", zone = "Asia/Seoul")
    public void daily() {
        run("매일");
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStart() {
        if (!catchUpOnStart) return;
        try {
            if (statSnapshotService.isUpToDate()) return;
        } catch (RuntimeException e) {
            log.warn("지표 집계 확인 실패 ({})", e.getClass().getSimpleName());
            return;
        }
        run("시작할 때");
    }

    // 지표가 실패해도 서버는 그대로. 다음 실행이 빠진 날부터 채움
    private void run(String when) {
        try {
            log.info("지표 집계({}): {}칸", when, statSnapshotService.snapshot());
        } catch (RuntimeException e) {
            log.warn("지표 집계 실패({}): {}", when, e.getClass().getSimpleName());
        }
    }
}
