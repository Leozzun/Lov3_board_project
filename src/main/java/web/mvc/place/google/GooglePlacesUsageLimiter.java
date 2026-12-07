package web.mvc.place.google;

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
 * Google Places 하루 호출 제한 (AiUsageLimiter와 같은 방식, 같은 표 ai_daily_usage)
 * - 호출 전에 먼저 1회 차감 (Google이 실패해도 차감 → 보수적)
 * - 별도 트랜잭션(REQUIRES_NEW): 호출한 쪽이 롤백돼도 횟수는 남음
 * - AI 전체 한도(ai.limit.total)에는 들어가지 않음
 */
@Component
public class GooglePlacesUsageLimiter {

    private final AiDailyUsageRepository usageRepository;
    private final Clock clock;
    private final Map<GoogleApi, Integer> limits = new EnumMap<>(GoogleApi.class);

    public GooglePlacesUsageLimiter(AiDailyUsageRepository usageRepository, Clock clock,
                                    @Value("${google.places.limit.text-search}") int textSearch,
                                    @Value("${google.places.limit.details}") int details) {
        this.usageRepository = usageRepository;
        this.clock = clock;
        limits.put(GoogleApi.GOOGLE_TEXT_SEARCH, textSearch);
        limits.put(GoogleApi.GOOGLE_DETAILS, details);
    }

    // 한도 안이면 1회 차감하고 true
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryAcquire(GoogleApi api) {
        LocalDate today = LocalDate.now(clock);
        usageRepository.ensureRow(today, api.name());
        return usageRepository.incrementIfBelow(today, api.name(), limits.get(api));
    }

    @Transactional(readOnly = true)
    public int todayCount(GoogleApi api) {
        return usageRepository.countsForDate(LocalDate.now(clock)).getOrDefault(api.name(), 0);
    }

    public int limit(GoogleApi api) {
        return limits.get(api);
    }
}
