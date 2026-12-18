package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// 서버가 켜질 때 학과 비교값이 비어 있는 과팅 신청(짝 찾는 중)을 채움 (U4-7, V47 배포 뒤 한 번). 비어 있는 게 없으면 조회 한 번
@Slf4j
@Component
@RequiredArgsConstructor
public class MeetingDepartmentKeyScheduler {

    private final MeetingDepartmentKeys meetingDepartmentKeys;

    @EventListener(ApplicationReadyEvent.class)
    public void onStart() {
        try {
            MeetingDepartmentKeys.Result r = meetingDepartmentKeys.refresh(null, true);
            if (r.changed() > 0) log.info("과팅 신청 학과 비교값 채움: {}건, 매칭 {}건", r.changed(), r.matches());
        } catch (RuntimeException e) {
            log.warn("과팅 신청 학과 비교값 채우기 실패 ({})", e.getClass().getSimpleName());
        }
    }
}
