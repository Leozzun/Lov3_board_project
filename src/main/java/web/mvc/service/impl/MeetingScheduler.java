package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import web.mvc.service.MeetingAdminService;

// 미팅 스케줄러 (U5-1, SPEC 9-2): 매주 과팅 초안 생성, 10분마다 상태 전환 + 마감까지 짝 없는 신청 만료(U5-2)
@Slf4j
@Component
@RequiredArgsConstructor
public class MeetingScheduler {

    private final MeetingAdminService meetingAdminService;
    private final web.mvc.service.MeetingMatchService matchService;

    @Scheduled(cron = "${meeting.draft.cron:0 0 9 * * MON}", zone = "Asia/Seoul")
    public void createWeeklyDrafts() {
        log.info("미팅 과팅 초안 생성 {}건", meetingAdminService.createWeeklyDrafts());
    }

    @Scheduled(cron = "${meeting.status.cron:0 */10 * * * *}", zone = "Asia/Seoul")
    public void updateStatuses() {
        int[] n = meetingAdminService.updateStatuses();
        if (n[0] + n[1] + n[2] + n[3] > 0) {
            log.info("미팅 상태 전환: 마감 {}건, 끝 {}건, 승인 안 된 초안 취소 {}건, 짝 없는 신청 만료 {}건", n[0], n[1], n[2], n[3]);
        }
        // 오픈채팅 링크 마감이 지난 매칭 (U5-3): 한 건씩 따로 트랜잭션, 한 건이 실패해도 나머지는 처리
        for (Long matchId : matchService.findLinkExpired()) {
            try {
                matchService.expireLink(matchId);
            } catch (RuntimeException e) {
                log.warn("링크 마감 처리 실패 match={} ({})", matchId, e.getClass().getSimpleName());
            }
        }
    }
}
