package web.mvc.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import web.mvc.repository.AiDailyUsageRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/**
 * AI 하루 호출 제한 (기능별 + 전체). 실제 비용 방어선 (Budgets 알림은 늦게 옴)
 * - 호출 전에 횟수를 먼저 차감 (Lambda가 실패해도 차감 → 보수적)
 * - 별도 트랜잭션(REQUIRES_NEW): 호출한 쪽이 롤백돼도 횟수는 남고, Lambda를 기다리는 동안 잠금을 잡지 않음
 */
@Component
public class AiUsageLimiter {

    private final AiDailyUsageRepository usageRepository;
    private final Clock clock;
    private final Map<AiFeature, Integer> limits = new EnumMap<>(AiFeature.class);
    private final int totalLimit;

    public AiUsageLimiter(AiDailyUsageRepository usageRepository, Clock clock,
                          @Value("${ai.limit.place-extract}") int placeExtract,
                          @Value("${ai.limit.safety-check}") int safetyCheck,
                          @Value("${ai.limit.selfie-screen}") int selfieScreen,
                          @Value("${ai.limit.group-intro}") int groupIntro,
                          @Value("${ai.limit.timetable-text:300}") int timetableText,
                          @Value("${ai.limit.timetable-image:100}") int timetableImage,
                          @Value("${ai.limit.total}") int totalLimit) {
        this.usageRepository = usageRepository;
        this.clock = clock;
        limits.put(AiFeature.PLACE_EXTRACT, placeExtract);
        limits.put(AiFeature.SAFETY_CHECK, safetyCheck);
        limits.put(AiFeature.SELFIE_SCREEN, selfieScreen);
        limits.put(AiFeature.GROUP_INTRO, groupIntro);
        limits.put(AiFeature.TIMETABLE_TEXT, timetableText);
        limits.put(AiFeature.TIMETABLE_IMAGE, timetableImage);
        this.totalLimit = totalLimit;
    }

    // 한도 안이면 1회 차감하고 true
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryAcquire(AiFeature feature) {
        LocalDate today = LocalDate.now(clock);
        usageRepository.ensureRow(today, feature.name());
        if (usageRepository.sumForDate(today, limits.keySet().stream().map(Enum::name).toList()) >= totalLimit) {
            return false;
        }
        return usageRepository.incrementIfBelow(today, feature.name(), limits.get(feature));
    }

    // 실패·거절 1건 기록 (지표용, U8). 호출한 쪽이 롤백돼도 남음
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AiFeature feature, AiOutcome outcome) {
        usageRepository.increment(LocalDate.now(clock), outcome.key(feature));
    }

    // 오늘 호출 횟수 (실패·거절 키는 뺌: 관리자 지표에서 따로 보여줌)
    @Transactional(readOnly = true)
    public Map<String, Integer> todayCounts() {
        Map<String, Integer> counts = usageRepository.countsForDate(LocalDate.now(clock));
        counts.keySet().removeIf(AiOutcome::isOutcomeKey);
        return counts;
    }

    public Map<AiFeature, Integer> limits() {
        return limits;
    }

    public int totalLimit() {
        return totalLimit;
    }
}
