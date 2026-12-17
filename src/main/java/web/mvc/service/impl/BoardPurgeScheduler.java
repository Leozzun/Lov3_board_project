package web.mvc.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import web.mvc.service.BoardCommentService;
import web.mvc.service.BoardService;
import web.mvc.service.ReportService;
import web.mvc.service.RetentionService;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.IntSupplier;

// 보관 기간 정리 (U8): 같은 시각에 RetentionService 규칙을 하나씩 실행. 하나가 실패해도 나머지는 돌고, 로그는 건수만 한 줄
// 삭제한 지 30일 지난 게시글·댓글 정리 + 어제까지의 조회수 중복 확인 기록 삭제 + 지워진 글·댓글의 신고 정리: 매일 새벽 4시 30분 (U3, SPEC 8장). 글이 지워지면 그 글 댓글은 DB에서 같이 삭제
@Slf4j
@Component
@RequiredArgsConstructor
public class BoardPurgeScheduler {

    private final BoardService boardService;
    private final BoardCommentService boardCommentService;
    private final ReportService reportService;
    private final RetentionService retentionService;

    @Scheduled(cron = "0 30 4 * * *", zone = "Asia/Seoul")
    public void purge() {
        log.info("삭제 게시글 완전 삭제 {}건, 삭제 댓글 정리 {}건, 지난 조회 기록 삭제 {}건, 지워진 글·댓글의 신고 정리 {}건",
                boardService.purgeDeleted(), boardCommentService.purgeDeleted(), boardService.purgeOldViews(), reportService.purgeOrphans());
        purgeExpired();
    }

    void purgeExpired() {
        Map<String, IntSupplier> rules = new LinkedHashMap<>();
        rules.put("미팅 기록", retentionService::purgeOldMeetingRecords);
        rules.put("탈퇴 회원 차단", retentionService::purgeWithdrawnBlocks);
        rules.put("인증 기록", retentionService::purgeOldEmailVerifications);
        rules.put("가입 차단 메일", retentionService::purgeOldBlockedEmails);
        rules.put("익명 확인 기록", retentionService::purgeOldRevealLogs);
        rules.put("탈퇴 회원 동의 기록", retentionService::purgeWithdrawnAgreements);
        rules.put("탈퇴 회원 정지 이유", retentionService::clearWithdrawnStatusReasons);
        rules.put("하루 사용 횟수", retentionService::purgeOldDailyUsage);
        rules.put("처리한 신고", retentionService::purgeHandledReports);
        rules.put("처리한 학교 요청", retentionService::purgeHandledDomainRequests);
        rules.put("지난 학기 시간표 공유", retentionService::clearPastTimetableShares);
        rules.put("시간표 신고", retentionService::purgeOldTimetableShareReports);
        rules.put("시간표 숨김 기록", retentionService::purgeOldTimetableShareHidden);

        StringJoiner counts = new StringJoiner(", ");
        for (Map.Entry<String, IntSupplier> rule : rules.entrySet()) {
            try {
                counts.add(rule.getKey() + " " + rule.getValue().getAsInt());
            } catch (RuntimeException e) {
                counts.add(rule.getKey() + " 실패");
                log.warn("보관 기간 정리 실패: {} ({})", rule.getKey(), e.getClass().getSimpleName());
            }
        }
        log.info("보관 기간 정리: {}", counts);
    }
}
