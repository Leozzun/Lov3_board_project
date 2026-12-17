package web.mvc.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import web.mvc.service.TimetableCatalogService;

// 시간표 비교값 규칙(TimetableShareHash.VERSION)이 바뀐 배포 뒤 서버가 켜질 때 저장된 값을 다시 계산 (SPEC 7-6). 바뀐 게 없으면 조회 두 번으로 끝
@Slf4j
@Component
public class TimetableKeyScheduler {

    private final TimetableCatalogService timetableCatalogService;
    private final boolean onStart;

    public TimetableKeyScheduler(TimetableCatalogService timetableCatalogService, @Value("${timetable.catalog.recalculate-on-start:true}") boolean onStart) {
        this.timetableCatalogService = timetableCatalogService;
        this.onStart = onStart;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStart() {
        if (!onStart) return;
        try {
            TimetableCatalogService.RecalculateResult r = timetableCatalogService.recalculateOldKeys();
            if (r.done() + r.failed() > 0) log.info("시간표 비교값 다시 계산: {}건, 실패 {}건", r.done(), r.failed());
        } catch (RuntimeException e) {
            log.warn("시간표 비교값 다시 계산 실패 ({})", e.getClass().getSimpleName());
        }
    }
}
