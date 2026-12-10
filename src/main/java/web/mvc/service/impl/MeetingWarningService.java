package web.mvc.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.domain.MeetingWarning;
import web.mvc.repository.MeetingWarningRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 미팅 경고·신청 제한 (U5-4, SPEC 9-10)
 * - 경고: 링크 미등록 1회, 24시간 안 취소 1회, 노쇼 확정 2회. 같은 회원·매칭·이유는 한 번만 (INSERT IGNORE + UNIQUE)
 * - 제한: 관리자가 취소하지 않은 경고를 받은 순서대로 보면서, 어떤 경고가 쌓인 순간 그 전 90일 합이 3 이상이면 그 순간부터 30일.
 *   저장하지 않고 볼 때마다 계산 → 관리자가 경고를 취소하면 바로 다시 계산됨
 * - 경고를 받으면 메일로 이유와 지금 누적(90일)만 알림 (매칭·상대 정보 없음)
 */
@Slf4j
@Service
public class MeetingWarningService {

    private final MeetingWarningRepository warningRepository;
    private final MeetingNotifier notifier;
    private final int windowDays;
    private final int limit;
    private final int restrictDays;

    public MeetingWarningService(MeetingWarningRepository warningRepository, MeetingNotifier notifier,
                                 @Value("${meeting.warning.window-days:90}") int windowDays,
                                 @Value("${meeting.warning.limit:3}") int limit,
                                 @Value("${meeting.warning.restrict-days:30}") int restrictDays) {
        this.warningRepository = warningRepository;
        this.notifier = notifier;
        this.windowDays = windowDays;
        this.limit = limit;
        this.restrictDays = restrictDays;
    }

    public record Item(Long warningId, String reason, int count, LocalDateTime regDate) {
    }

    // until이 null이면 제한 없음. items = 지금 셈에 들어가는(90일 안, 취소 안 된) 경고
    public record Restriction(LocalDateTime until, long total, int limit, List<Item> items) {
    }

    // 경고 1건 (호출한 쪽 트랜잭션 안, 보통 모임 행 잠금 뒤). 새로 쌓였으면 메일 → true
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean add(Long memberNo, String email, String reason, int count, Long matchId, LocalDateTime now) {
        if (warningRepository.insertIgnore(memberNo, reason, count, matchId, now) != 1) return false;
        Restriction r = restriction(memberNo, now);
        notifier.warned(email, reason, count, r.total(), r.limit(), r.until());
        log.info("미팅 경고 member={} reason={} count={} match={} 누적={}", memberNo, reason, count, matchId, r.total());
        return true;
    }

    @Transactional(readOnly = true)
    public Restriction restriction(Long memberNo, LocalDateTime now) {
        List<MeetingWarning> ws = warningRepository.findActiveSince(memberNo, now.minusDays(windowDays + restrictDays));
        LocalDateTime until = restrictedUntil(ws.stream().map(w -> new Item(w.getMeetingWarningId(), w.getReason(), w.getCount(), w.getRegDate())).toList(),
                now, windowDays, limit, restrictDays);
        LocalDateTime since = now.minusDays(windowDays);
        List<Item> current = ws.stream().filter(w -> !w.getRegDate().isBefore(since))
                .map(w -> new Item(w.getMeetingWarningId(), w.getReason(), w.getCount(), w.getRegDate())).toList();
        return new Restriction(until, current.stream().mapToLong(Item::count).sum(), limit, current.reversed());
    }

    // 순수 계산 (단위 테스트용). items는 받은 순서, 관리자 취소분은 이미 빠진 상태
    static LocalDateTime restrictedUntil(List<Item> items, LocalDateTime now, int windowDays, int limit, int restrictDays) {
        LocalDateTime until = null;
        for (int i = 0; i < items.size(); i++) {
            LocalDateTime t = items.get(i).regDate();
            long sum = 0;
            for (int j = 0; j <= i; j++) {
                LocalDateTime tj = items.get(j).regDate();
                if (tj.isAfter(t.minusDays(windowDays))) sum += items.get(j).count();
            }
            if (sum >= limit) {
                LocalDateTime end = t.plusDays(restrictDays);
                if (until == null || end.isAfter(until)) until = end;
            }
        }
        return until != null && until.isAfter(now) ? until : null;
    }
}
